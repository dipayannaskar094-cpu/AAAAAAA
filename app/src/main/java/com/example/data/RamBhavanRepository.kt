package com.example.data

import android.content.Context
import com.example.R
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class RamBhavanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdmin(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Please sign in with an authorized Google account.")
        val email = user.email?.trim() ?: ""
        check(user.isEmailVerified && email.isNotEmpty()) {
            "Verified Google account required to access Ram Bhavan."
        }
        return user.uid to email
    }

    fun isPrimaryOwner(): Boolean {
        val user = auth.currentUser ?: return false
        val email = user.email?.trim() ?: return false
        return user.isEmailVerified && email.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true)
    }

    private fun requirePrimaryOwner(): Pair<String, String> {
        val (uid, email) = requireAdmin()
        check(email.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true)) {
            "Only the primary owner (${AdminConfig.AUTHORIZED_EMAIL}) can perform this action."
        }
        return uid to email
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.clean(): Map<String, Any> =
        filterValues { it != null } as Map<String, Any>

    private inline fun <reified T> observeCollection(
        collectionName: String,
    ): Flow<List<T>> = flow {
        val (uid, _) = requireAdmin()
        emitAll(
            db.collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, collectionName)
                    }
                    throw error
                }
        )
    }

    fun observeRooms(): Flow<List<Room>> = observeCollection<Room>("rooms")
        .map { list -> list.sortedWith(compareBy({ it.floor }, { it.roomNumber })) }

    fun observeTenants(): Flow<List<Tenant>> = observeCollection<Tenant>("tenants")
        .map { list -> list.sortedWith(compareBy({ it.status != TenantStatus.ACTIVE.name }, { it.roomNumber }, { it.fullName })) }

    fun observeObligations(): Flow<List<RentObligation>> = observeCollection<RentObligation>("rent_obligations")
        .map { list -> list.sortedWith(compareByDescending<RentObligation> { it.billingMonth }.thenBy { it.roomNumber }) }

    fun observePayments(): Flow<List<PaymentRecord>> = observeCollection<PaymentRecord>("payments")
        .map { list -> list.sortedWith(compareByDescending<PaymentRecord> { it.paymentDate }.thenByDescending { it.receiptNumber }) }

    fun observeExpenses(): Flow<List<Expense>> = observeCollection<Expense>("expenses")
        .map { list -> list.sortedWith(compareByDescending<Expense> { it.date }.thenBy { it.title }) }

    fun observeNotifications(): Flow<List<NotificationItem>> = observeCollection<NotificationItem>("notifications")
        .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeAuditLogs(): Flow<List<AuditLog>> = observeCollection<AuditLog>("audit_logs")
        .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeCoAdmins(): Flow<List<CoAdmin>> = flow {
        val (uid, _) = requirePrimaryOwner()
        emitAll(
            db.collection("co_admins")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CoAdmin::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.email }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "co_admins")
                    }
                    throw error
                }
        )
    }

    fun observeSettings(): Flow<AppSettings?> = flow {
        val (uid, _) = requireAdmin()
        val ref = db.collection("settings").document("main")
        emitAll(
            ref.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    // --- Bootstrap Admin & Default Settings ---
    suspend fun ensureAdminAndSettings(displayName: String): Result<Unit> {
        var path = "admins"
        return try {
            val (uid, email) = requireAdmin()
            val adminRef = db.collection("admins").document(uid)
            path = adminRef.path
            val adminSnap = adminRef.get().await()
            if (!adminSnap.exists()) {
                adminRef.set(
                    mapOf(
                        "uid" to uid,
                        "email" to email,
                        "displayName" to displayName.ifBlank { "Property Owner" }.take(120),
                        "propertyName" to AdminConfig.PROPERTY_NAME,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            if (isPrimaryOwner()) {
                val settingsRef = db.collection("settings").document("main")
                path = settingsRef.path
                if (!settingsRef.get().await().exists()) {
                    settingsRef.set(
                        mapOf(
                            "defaultBillingCycle" to BillingCycle.FIXED_DATE.name,
                            "defaultDueDay" to 5L,
                            "customCategories" to emptyList<String>(),
                            "reminderDaysBefore" to 3L,
                            "autoRemindersEnabled" to true,
                            "paymentAlertsEnabled" to true,
                            "overdueAlertsEnabled" to true,
                            "expenseAlertsEnabled" to true,
                            "currencySymbol" to AdminConfig.CURRENCY_SYMBOL,
                            "timezone" to AdminConfig.TIMEZONE_ID,
                            "propertyName" to AdminConfig.PROPERTY_NAME,
                            "propertyBengaliName" to AdminConfig.PROPERTY_BENGALI_NAME,
                            "appMode" to AppMode.CLIENT.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            val propRef = db.collection("properties").document("ram_bhavan")
            path = propRef.path
            if (!propRef.get().await().exists()) {
                propRef.set(
                    mapOf(
                        "name" to AdminConfig.PROPERTY_NAME,
                        "bengaliName" to AdminConfig.PROPERTY_BENGALI_NAME,
                        "address" to "Kolkata, West Bengal",
                        "totalFloors" to 3L,
                        "ownerName" to displayName.ifBlank { "Owner" }.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Co-Admin Management (Primary Owner Only) ---
    suspend fun addCoAdmin(emailInput: String, displayNameInput: String): Result<Unit> {
        var path = "co_admins"
        return try {
            val (_, ownerEmail) = requirePrimaryOwner()
            val cleanEmail = emailInput.trim().lowercase(Locale.ROOT)
            require(cleanEmail.length in 5..200 && Regex("^[^/\\s@]+@[^/\\s@]+\\.[^/\\s@]+$").matches(cleanEmail)) {
                "Enter a valid Google email address."
            }
            require(!cleanEmail.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true)) {
                "This email is already the primary owner."
            }
            val cleanName = displayNameInput.trim().ifBlank { cleanEmail.substringBefore("@") }.take(120)
            val docRef = db.collection("co_admins").document(cleanEmail)
            path = docRef.path
            val existing = docRef.get().await()
            val batch = db.batch()
            if (existing.exists()) {
                batch.update(
                    docRef,
                    mapOf(
                        "displayName" to cleanName,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    docRef,
                    mapOf(
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "addedByEmail" to ownerEmail.lowercase(Locale.ROOT),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            addAuditToBatch(batch, "CO_ADMIN_ADDED", "co_admin", cleanEmail, "Authorized co-admin $cleanName ($cleanEmail)", ownerEmail)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeCoAdmin(coAdmin: CoAdmin): Result<Unit> {
        val cleanEmail = coAdmin.email.ifBlank { coAdmin.id }.trim().lowercase(Locale.ROOT)
        val path = "co_admins/$cleanEmail"
        return try {
            val (_, ownerEmail) = requirePrimaryOwner()
            require(cleanEmail.isNotEmpty() && !cleanEmail.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true)) {
                "Cannot remove the primary owner."
            }
            val batch = db.batch()
            batch.delete(db.collection("co_admins").document(cleanEmail))
            addAuditToBatch(batch, "CO_ADMIN_REMOVED", "co_admin", cleanEmail, "Removed co-admin ${coAdmin.displayName} ($cleanEmail)", ownerEmail)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Room Management ---
    suspend fun saveRoom(
        existingRoomId: String?,
        roomNumber: String,
        floor: Long,
        monthlyRent: Double,
        status: RoomOccupancyStatus,
        notes: String?,
        existingOccupiedTenantId: String? = null,
        existingOccupiedTenantName: String? = null,
    ): Result<String> {
        var path = "rooms"
        return try {
            val (_, email) = requireAdmin()
            val cleanNumber = roomNumber.trim().take(30)
            require(cleanNumber.isNotEmpty()) { "Room number is required." }
            require(floor in 0..100) { "Floor must be between 0 and 100." }
            require(monthlyRent >= 0.0 && monthlyRent <= 10_000_000.0) { "Enter a valid monthly rent." }

            val docRef = if (existingRoomId.isNullOrBlank()) {
                db.collection("rooms").document()
            } else {
                db.collection("rooms").document(existingRoomId)
            }
            path = docRef.path

            val batch = db.batch()
            if (existingRoomId.isNullOrBlank()) {
                val payload = mapOf(
                    "roomNumber" to cleanNumber,
                    "floor" to floor,
                    "monthlyRent" to monthlyRent,
                    "occupancyStatus" to status.name,
                    "currentTenantId" to existingOccupiedTenantId,
                    "currentTenantName" to existingOccupiedTenantName,
                    "notes" to notes?.trim()?.take(1000)?.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).clean()
                batch.set(docRef, payload)
                addAuditToBatch(batch, "ROOM_CREATED", "room", docRef.id, "Added Room $cleanNumber (Floor $floor)", email)
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "roomNumber" to cleanNumber,
                    "floor" to floor,
                    "monthlyRent" to monthlyRent,
                    "occupancyStatus" to status.name,
                    "notes" to (notes?.trim()?.take(1000) ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (status != RoomOccupancyStatus.OCCUPIED) {
                    payload["currentTenantId"] = ""
                    payload["currentTenantName"] = ""
                }
                batch.update(docRef, payload.clean())
                addAuditToBatch(batch, "ROOM_UPDATED", "room", docRef.id, "Updated Room $cleanNumber", email)
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVacantRoom(room: Room): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val (_, email) = requirePrimaryOwner()
            check(room.statusEnum != RoomOccupancyStatus.OCCUPIED) {
                "Cannot delete an occupied room. Archive or move the tenant first."
            }
            val batch = db.batch()
            batch.delete(db.collection("rooms").document(room.id))
            addAuditToBatch(batch, "ROOM_DELETED", "room", room.id, "Deleted vacant Room ${room.roomNumber}", email)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun normalizeIdNumber(idType: String, raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return ""
        return if (idType.equals("Aadhaar", ignoreCase = true)) {
            val digits = trimmed.filter { it.isDigit() }
            require(digits.length == 4 || digits.length == 12) {
                "Enter full 12-digit Aadhaar number, last 4 digits, or leave blank."
            }
            digits
        } else {
            require(trimmed.length in 4..20 && Regex("^[a-zA-Z0-9\\- ]{4,20}$").matches(trimmed)) {
                "ID number must be 4–20 letters, digits, spaces, or hyphens."
            }
            trimmed
        }
    }

    // --- Tenant Management ---
    suspend fun addTenantAndAssignRoom(
        fullName: String,
        phoneNumber: String,
        idType: String,
        maskedAadhaar: String,
        room: Room,
        monthlyRent: Double,
        securityDeposit: Double,
        moveInDate: String,
        dueDay: Long,
        billingCycle: BillingCycle,
        notes: String?,
        openingPendingMonths: Int = 0,
        openingPendingAmountPerMonth: Double? = null,
    ): Result<String> {
        var path = "tenants"
        return try {
            val (_, email) = requireAdmin()
            require(fullName.trim().isNotEmpty()) { "Tenant name is required." }
            require(phoneNumber.trim().length in 6..25) { "Enter a valid phone number." }
            require(monthlyRent > 0.0) { "Monthly rent must be greater than ₹0." }
            require(securityDeposit >= 0.0) { "Security deposit cannot be negative." }
            require(Formatters.isValidIsoDate(moveInDate)) { "Move-in date must be YYYY-MM-DD." }
            require(openingPendingMonths in 0..24) { "Previous pending months must be between 0 and 24." }
            if (openingPendingAmountPerMonth != null) {
                require(openingPendingAmountPerMonth >= 0.0) { "Pending rent per month cannot be negative." }
            }
            val cleanIdNumber = normalizeIdNumber(idType, maskedAadhaar)
            check(room.statusEnum == RoomOccupancyStatus.VACANT && room.currentTenantId.isNullOrBlank()) {
                "Room ${room.roomNumber} is already assigned. Choose a vacant room to avoid duplicate assignment."
            }

            val tenantRef = db.collection("tenants").document()
            val roomRef = db.collection("rooms").document(room.id)
            path = tenantRef.path

            val today = Formatters.todayIso()
            val yesterday = Formatters.isoToEpochMillis(today)
                ?.let { Formatters.epochMillisToIso(it - 86_400_000L) }
                ?: today

            // First rent due date is 1 full month after entry so new tenants are never immediately overdue
            val (firstMonth, firstDueDate) = Formatters.computeFirstDueDate(
                moveInDate = moveInDate,
                billingCycle = billingCycle,
                fixedDueDay = dueDay.toInt(),
            )
            val initStatus = Formatters.effectiveStatus(monthlyRent, 0.0, firstDueDate, today)

            // Build opening arrears obligations for existing tenants who already owe previous months
            val arrearAmount = openingPendingAmountPerMonth?.takeIf { it > 0.0 } ?: monthlyRent
            val openingArrearsEntries = if (openingPendingMonths > 0) {
                val monthBeforeFirst = Formatters.shiftMonth(firstMonth, -1)
                val currentMonth = Formatters.currentMonthKey()
                val anchorMonth = if (currentMonth < monthBeforeFirst) currentMonth else monthBeforeFirst
                (openingPendingMonths - 1 downTo 0).map { offset ->
                    val pastMonth = Formatters.shiftMonth(anchorMonth, -offset)
                    val computedDue = Formatters.computeDueDate(pastMonth, billingCycle, moveInDate, dueDay.toInt())
                    val pastDueDate = if (computedDue >= today) yesterday else computedDue
                    Triple(pastMonth, pastDueDate, Formatters.effectiveStatus(arrearAmount, 0.0, pastDueDate, today))
                }
            } else {
                emptyList()
            }

            db.runTransaction { tx ->
                val freshRoom = tx.get(roomRef)
                val freshStatus = freshRoom.getString("occupancyStatus") ?: ""
                val existingTid = freshRoom.getString("currentTenantId") ?: ""
                if (freshStatus == RoomOccupancyStatus.OCCUPIED.name && existingTid.isNotBlank()) {
                    throw IllegalStateException("Room ${room.roomNumber} was just assigned to another tenant.")
                }

                val tenantPayload = mapOf(
                    "fullName" to fullName.trim().take(150),
                    "phoneNumber" to phoneNumber.trim().take(25),
                    "idType" to idType.trim().take(60),
                    "maskedAadhaar" to cleanIdNumber.ifEmpty { null },
                    "roomId" to room.id,
                    "roomNumber" to room.roomNumber,
                    "monthlyRent" to monthlyRent,
                    "securityDeposit" to securityDeposit,
                    "moveInDate" to moveInDate,
                    "dueDay" to dueDay.coerceIn(1L, 31L),
                    "billingCycle" to billingCycle.name,
                    "status" to TenantStatus.ACTIVE.name,
                    "notes" to notes?.trim()?.take(2000)?.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).clean()
                tx.set(tenantRef, tenantPayload)

                tx.update(
                    roomRef,
                    mapOf(
                        "occupancyStatus" to RoomOccupancyStatus.OCCUPIED.name,
                        "currentTenantId" to tenantRef.id,
                        "currentTenantName" to fullName.trim().take(150),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                // Save previous pending months (opening arrears)
                openingArrearsEntries.forEach { (pastMonth, pastDueDate, pastStatus) ->
                    val pastObRef = db.collection("rent_obligations").document("${tenantRef.id}_$pastMonth")
                    tx.set(
                        pastObRef,
                        mapOf(
                            "tenantId" to tenantRef.id,
                            "tenantName" to fullName.trim().take(150),
                            "roomId" to room.id,
                            "roomNumber" to room.roomNumber,
                            "billingMonth" to pastMonth,
                            "dueDate" to pastDueDate,
                            "amountDue" to arrearAmount,
                            "amountPaid" to 0.0,
                            "status" to pastStatus.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                // Save upcoming first-cycle obligation (1 month after move-in)
                val obRef = db.collection("rent_obligations").document("${tenantRef.id}_$firstMonth")
                tx.set(
                    obRef,
                    mapOf(
                        "tenantId" to tenantRef.id,
                        "tenantName" to fullName.trim().take(150),
                        "roomId" to room.id,
                        "roomNumber" to room.roomNumber,
                        "billingMonth" to firstMonth,
                        "dueDate" to firstDueDate,
                        "amountDue" to monthlyRent,
                        "amountPaid" to 0.0,
                        "status" to initStatus.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val arrearNote = if (openingPendingMonths > 0) {
                    " + $openingPendingMonths opening pending mo (${Formatters.formatInr(arrearAmount * openingPendingMonths)})"
                } else ""
                val logRef = db.collection("audit_logs").document()
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "TENANT_ADDED",
                        "entityType" to "tenant",
                        "entityId" to tenantRef.id,
                        "summary" to "Added ${fullName.trim()} to Room ${room.roomNumber} (${Formatters.formatInr(monthlyRent)}/mo; first due ${Formatters.displayDate(firstDueDate)}$arrearNote)",
                        "actorEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()

            Result.success(tenantRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTenant(
        tenant: Tenant,
        fullName: String,
        phoneNumber: String,
        idType: String,
        maskedAadhaar: String,
        monthlyRent: Double,
        securityDeposit: Double,
        moveInDate: String,
        dueDay: Long,
        billingCycle: BillingCycle,
        notes: String?,
    ): Result<Unit> {
        val path = "tenants/${tenant.id}"
        return try {
            val (_, email) = requireAdmin()
            require(fullName.trim().isNotEmpty()) { "Tenant name is required." }
            require(phoneNumber.trim().length in 6..25) { "Enter a valid phone number." }
            require(monthlyRent > 0.0) { "Monthly rent must be greater than ₹0." }
            require(Formatters.isValidIsoDate(moveInDate)) { "Move-in date must be YYYY-MM-DD." }
            val cleanAadhaar = normalizeIdNumber(idType, maskedAadhaar)

            val batch = db.batch()
            batch.update(
                db.collection("tenants").document(tenant.id),
                mapOf(
                    "fullName" to fullName.trim().take(150),
                    "phoneNumber" to phoneNumber.trim().take(25),
                    "idType" to idType.trim().take(60),
                    "maskedAadhaar" to cleanAadhaar,
                    "monthlyRent" to monthlyRent,
                    "securityDeposit" to securityDeposit,
                    "moveInDate" to moveInDate,
                    "dueDay" to dueDay.coerceIn(1L, 31L),
                    "billingCycle" to billingCycle.name,
                    "notes" to (notes?.trim()?.take(2000) ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (tenant.statusEnum == TenantStatus.ACTIVE && tenant.roomId.isNotBlank()) {
                batch.update(
                    db.collection("rooms").document(tenant.roomId),
                    mapOf(
                        "currentTenantName" to fullName.trim().take(150),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            addAuditToBatch(batch, "TENANT_UPDATED", "tenant", tenant.id, "Updated profile for ${fullName.trim()}", email)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun archiveTenant(tenant: Tenant, moveOutDate: String): Result<Unit> {
        val path = "tenants/${tenant.id}"
        return try {
            val (_, email) = requireAdmin()
            val safeDate = if (Formatters.isValidIsoDate(moveOutDate)) moveOutDate else Formatters.todayIso()
            val batch = db.batch()
            batch.update(
                db.collection("tenants").document(tenant.id),
                mapOf(
                    "status" to TenantStatus.ARCHIVED.name,
                    "moveOutDate" to safeDate,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (tenant.roomId.isNotBlank()) {
                batch.update(
                    db.collection("rooms").document(tenant.roomId),
                    mapOf(
                        "occupancyStatus" to RoomOccupancyStatus.VACANT.name,
                        "currentTenantId" to "",
                        "currentTenantName" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            addAuditToBatch(
                batch,
                "TENANT_ARCHIVED",
                "tenant",
                tenant.id,
                "Archived ${tenant.fullName} (moved out $safeDate); Room ${tenant.roomNumber} vacated",
                email,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTenantPermanently(
        tenant: Tenant,
        relatedObligationIds: List<String>,
    ): Result<Unit> {
        val path = "tenants/${tenant.id}"
        return try {
            val (_, email) = requirePrimaryOwner()
            val shouldVacateRoom = if (tenant.roomId.isNotBlank() && tenant.statusEnum == TenantStatus.ACTIVE) {
                val roomSnap = db.collection("rooms").document(tenant.roomId).get().await()
                roomSnap.exists() && roomSnap.getString("currentTenantId") == tenant.id
            } else {
                false
            }

            // Delete obligations in safe chunks first (keeping immutable payments intact for audit)
            val chunks = relatedObligationIds.distinct().filter { it.isNotBlank() }.chunked(380)
            chunks.forEach { chunk ->
                val obBatch = db.batch()
                chunk.forEach { obId ->
                    obBatch.delete(db.collection("rent_obligations").document(obId))
                }
                obBatch.commit().await()
            }

            val finalBatch = db.batch()
            finalBatch.delete(db.collection("tenants").document(tenant.id))
            if (shouldVacateRoom) {
                finalBatch.update(
                    db.collection("rooms").document(tenant.roomId),
                    mapOf(
                        "occupancyStatus" to RoomOccupancyStatus.VACANT.name,
                        "currentTenantId" to "",
                        "currentTenantName" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            addAuditToBatch(
                finalBatch,
                "TENANT_DELETED",
                "tenant",
                tenant.id,
                "Permanently deleted ${tenant.fullName} (Room ${tenant.roomNumber}); removed ${relatedObligationIds.size} rent obligation(s)" +
                    if (shouldVacateRoom) " and vacated room" else "",
                email,
            )
            finalBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Rent Obligations (Idempotent Monthly Generation) ---
    suspend fun ensureMonthlyObligations(
        tenants: List<Tenant>,
        existingObligations: List<RentObligation>,
        targetMonthKey: String,
    ): Result<Int> {
        return try {
            val (_, _) = requireAdmin()
            val existingKeys = existingObligations.map { "${it.tenantId}_${it.billingMonth}" }.toSet()
            val activeTenants = tenants.filter { it.statusEnum == TenantStatus.ACTIVE }
            val today = Formatters.todayIso()
            val batch = db.batch()
            var createdCount = 0

            activeTenants.forEach { tenant ->
                val (firstBillableMonth, _) = Formatters.computeFirstDueDate(
                    moveInDate = tenant.moveInDate,
                    billingCycle = tenant.billingCycleEnum,
                    fixedDueDay = tenant.dueDay.toInt(),
                )
                if (firstBillableMonth.length == 7 && firstBillableMonth <= targetMonthKey) {
                    val months = Formatters.monthsBetweenInclusive(firstBillableMonth, targetMonthKey)
                    months.forEach { m ->
                        val docId = "${tenant.id}_$m"
                        if (docId !in existingKeys && createdCount < 400) {
                            val dueDate = Formatters.computeDueDate(
                                monthKey = m,
                                billingCycle = tenant.billingCycleEnum,
                                moveInDate = tenant.moveInDate,
                                fixedDueDay = tenant.dueDay.toInt(),
                            )
                            val status = Formatters.effectiveStatus(tenant.monthlyRent, 0.0, dueDate, today)
                            batch.set(
                                db.collection("rent_obligations").document(docId),
                                mapOf(
                                    "tenantId" to tenant.id,
                                    "tenantName" to tenant.fullName,
                                    "roomId" to tenant.roomId,
                                    "roomNumber" to tenant.roomNumber,
                                    "billingMonth" to m,
                                    "dueDate" to dueDate,
                                    "amountDue" to tenant.monthlyRent,
                                    "amountPaid" to 0.0,
                                    "status" to status.name,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            )
                            createdCount++
                        }
                    }
                }
            }
            if (createdCount > 0) {
                batch.commit().await()
            }
            Result.success(createdCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rent_obligations")
            Result.failure(e)
        }
    }

    // --- Record Rent Payment (Atomic Transaction + Duplicate Prevention + Receipt + Audit) ---
    suspend fun recordPayment(
        obligation: RentObligation,
        amountPaid: Double,
        paymentDate: String,
        paymentMethod: PaymentMethod,
        transactionRef: String?,
        notes: String?,
        idempotencyKey: String,
    ): Result<PaymentRecord> {
        var path = "payments"
        return try {
            val (_, email) = requireAdmin()
            require(amountPaid > 0.0) { "Payment amount must be greater than ₹0." }
            require(Formatters.isValidIsoDate(paymentDate)) { "Payment date must be YYYY-MM-DD." }

            val obRef = db.collection("rent_obligations").document(obligation.id)
            val safePayId = "pay_${idempotencyKey.replace(Regex("[^a-zA-Z0-9_-]"), "")}".take(100)
            val payRef = db.collection("payments").document(safePayId)
            val receiptNo = "RB-${obligation.billingMonth.replace("-", "")}-${safePayId.takeLast(5).uppercase(Locale.US)}"
            path = payRef.path

            val createdRecord = db.runTransaction { tx ->
                val existingPay = tx.get(payRef)
                if (existingPay.exists()) {
                    throw IllegalStateException("This payment was already recorded (duplicate prevented).")
                }
                val obSnap = tx.get(obRef)
                if (!obSnap.exists()) {
                    throw IllegalStateException("Rent obligation not found. Please refresh and retry.")
                }
                val currentPaid = obSnap.getDouble("amountPaid") ?: 0.0
                val amountDue = obSnap.getDouble("amountDue") ?: obligation.amountDue
                val dueDate = obSnap.getString("dueDate") ?: obligation.dueDate
                val remaining = (amountDue - currentPaid).coerceAtLeast(0.0)
                if (amountPaid > remaining + 0.01) {
                    throw IllegalStateException("Amount exceeds remaining due of ${Formatters.formatInr(remaining)}.")
                }

                val newPaidTotal = currentPaid + amountPaid
                val newStatus = Formatters.effectiveStatus(amountDue, newPaidTotal, dueDate)

                tx.update(
                    obRef,
                    mapOf(
                        "amountPaid" to newPaidTotal,
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val payMap = mapOf(
                    "obligationId" to obligation.id,
                    "tenantId" to obligation.tenantId,
                    "tenantName" to obligation.tenantName,
                    "roomId" to obligation.roomId,
                    "roomNumber" to obligation.roomNumber,
                    "billingMonth" to obligation.billingMonth,
                    "amountPaid" to amountPaid,
                    "paymentDate" to paymentDate,
                    "paymentMethod" to paymentMethod.name,
                    "transactionRef" to transactionRef?.trim()?.take(120)?.ifEmpty { null },
                    "receiptNumber" to receiptNo,
                    "status" to PaymentRecordStatus.RECORDED.name,
                    "notes" to notes?.trim()?.take(1000)?.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).clean()
                tx.set(payRef, payMap)

                val notifRef = db.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to "Payment Received — Room ${obligation.roomNumber}",
                        "message" to "${Formatters.formatInr(amountPaid)} (${paymentMethod.label}) from ${obligation.tenantName} for ${Formatters.monthLabel(obligation.billingMonth)}. Receipt: $receiptNo",
                        "type" to NotificationType.PAYMENT_RECEIVED.name,
                        "relatedId" to safePayId,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val logRef = db.collection("audit_logs").document()
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "PAYMENT_RECORDED",
                        "entityType" to "payment",
                        "entityId" to safePayId,
                        "summary" to "Recorded ${Formatters.formatInr(amountPaid)} from ${obligation.tenantName} (Room ${obligation.roomNumber}, ${obligation.billingMonth}) via ${paymentMethod.label}",
                        "actorEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                PaymentRecord(
                    id = safePayId,
                    obligationId = obligation.id,
                    tenantId = obligation.tenantId,
                    tenantName = obligation.tenantName,
                    roomId = obligation.roomId,
                    roomNumber = obligation.roomNumber,
                    billingMonth = obligation.billingMonth,
                    amountPaid = amountPaid,
                    paymentDate = paymentDate,
                    paymentMethod = paymentMethod.name,
                    transactionRef = transactionRef?.trim()?.ifEmpty { null },
                    receiptNumber = receiptNo,
                    status = PaymentRecordStatus.RECORDED.name,
                    notes = notes?.trim()?.ifEmpty { null },
                )
            }.await()

            Result.success(createdRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun correctPaymentMetadata(
        payment: PaymentRecord,
        paymentMethod: PaymentMethod,
        transactionRef: String,
        correctionNote: String,
        notes: String,
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val (_, email) = requireAdmin()
            require(correctionNote.trim().isNotEmpty()) { "A correction reason is required for the audit log." }
            val batch = db.batch()
            batch.update(
                db.collection("payments").document(payment.id),
                mapOf(
                    "status" to PaymentRecordStatus.CORRECTED.name,
                    "paymentMethod" to paymentMethod.name,
                    "transactionRef" to transactionRef.trim().take(120),
                    "correctionNote" to correctionNote.trim().take(1000),
                    "notes" to notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            addAuditToBatch(
                batch,
                "PAYMENT_CORRECTED",
                "payment",
                payment.id,
                "Corrected metadata on ${payment.receiptNumber}: ${correctionNote.trim()}",
                email,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePayment(payment: PaymentRecord): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val (_, email) = requirePrimaryOwner()
            val payRef = db.collection("payments").document(payment.id)
            val obRef = if (payment.obligationId.isNotBlank()) {
                db.collection("rent_obligations").document(payment.obligationId)
            } else null

            db.runTransaction { tx ->
                val obSnap = obRef?.let { tx.get(it) }
                if (obSnap != null && obSnap.exists()) {
                    val currentPaid = obSnap.getDouble("amountPaid") ?: 0.0
                    val amountDue = obSnap.getDouble("amountDue") ?: 0.0
                    val dueDate = obSnap.getString("dueDate") ?: Formatters.todayIso()
                    val updatedPaid = (currentPaid - payment.amountPaid).coerceAtLeast(0.0)
                    val newStatus = Formatters.effectiveStatus(amountDue, updatedPaid, dueDate)
                    tx.update(
                        obRef,
                        mapOf(
                            "amountPaid" to updatedPaid,
                            "status" to newStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                tx.delete(payRef)
                val logRef = db.collection("audit_logs").document()
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "PAYMENT_DELETED",
                        "entityType" to "payment",
                        "entityId" to payment.id,
                        "summary" to "Deleted payment ${payment.receiptNumber} (${Formatters.formatInr(payment.amountPaid)}) for ${payment.tenantName}",
                        "actorEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Expense Management ---
    suspend fun saveExpense(
        existingExpenseId: String?,
        title: String,
        category: String,
        amount: Double,
        date: String,
        roomNumber: String?,
        paymentMethod: PaymentMethod,
        vendorName: String?,
        description: String?,
        receiptUri: String?,
    ): Result<String> {
        var path = "expenses"
        return try {
            val (_, email) = requireAdmin()
            require(title.trim().isNotEmpty()) { "Expense title is required." }
            require(category.trim().isNotEmpty()) { "Expense category is required." }
            require(amount > 0.0) { "Amount must be greater than ₹0." }
            require(Formatters.isValidIsoDate(date)) { "Date must be YYYY-MM-DD." }

            val monthKey = date.substring(0, 7)
            val docRef = if (existingExpenseId.isNullOrBlank()) {
                db.collection("expenses").document()
            } else {
                db.collection("expenses").document(existingExpenseId)
            }
            path = docRef.path

            val batch = db.batch()
            if (existingExpenseId.isNullOrBlank()) {
                batch.set(
                    docRef,
                    mapOf(
                        "title" to title.trim().take(150),
                        "category" to category.trim().take(80),
                        "amount" to amount,
                        "date" to date,
                        "monthKey" to monthKey,
                        "propertyName" to AdminConfig.PROPERTY_NAME,
                        "roomNumber" to roomNumber?.trim()?.take(30)?.ifEmpty { null },
                        "paymentMethod" to paymentMethod.name,
                        "vendorName" to vendorName?.trim()?.take(150)?.ifEmpty { null },
                        "description" to description?.trim()?.take(2000)?.ifEmpty { null },
                        "receiptUri" to receiptUri?.trim()?.take(1000)?.ifEmpty { null },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).clean()
                )
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "title" to "New Expense — ${category.trim()}",
                        "message" to "${title.trim()} • ${Formatters.formatInr(amount)} (${paymentMethod.label}) on ${Formatters.displayDate(date)}",
                        "type" to NotificationType.NEW_EXPENSE.name,
                        "relatedId" to docRef.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                addAuditToBatch(batch, "EXPENSE_ADDED", "expense", docRef.id, "Added expense ${title.trim()} (${Formatters.formatInr(amount)})", email)
            } else {
                batch.update(
                    docRef,
                    mapOf(
                        "title" to title.trim().take(150),
                        "category" to category.trim().take(80),
                        "amount" to amount,
                        "date" to date,
                        "monthKey" to monthKey,
                        "propertyName" to AdminConfig.PROPERTY_NAME,
                        "roomNumber" to (roomNumber?.trim()?.take(30) ?: ""),
                        "paymentMethod" to paymentMethod.name,
                        "vendorName" to (vendorName?.trim()?.take(150) ?: ""),
                        "description" to (description?.trim()?.take(2000) ?: ""),
                        "receiptUri" to (receiptUri?.trim()?.take(1000) ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                addAuditToBatch(batch, "EXPENSE_UPDATED", "expense", docRef.id, "Updated expense ${title.trim()} (${Formatters.formatInr(amount)})", email)
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expense: Expense): Result<Unit> {
        val path = "expenses/${expense.id}"
        return try {
            val (_, email) = requirePrimaryOwner()
            val batch = db.batch()
            batch.delete(db.collection("expenses").document(expense.id))
            addAuditToBatch(batch, "EXPENSE_DELETED", "expense", expense.id, "Deleted expense ${expense.title} (${Formatters.formatInr(expense.amount)})", email)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireAdmin()
            db.collection("notifications").document(notificationId).update(
                mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(ids: List<String>): Result<Unit> {
        return try {
            requireAdmin()
            if (ids.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            ids.take(400).forEach { id ->
                batch.update(
                    db.collection("notifications").document(id),
                    mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun clearAllNotifications(ids: List<String>): Result<Unit> {
        return try {
            requirePrimaryOwner()
            if (ids.isEmpty()) return Result.success(Unit)
            ids.distinct().filter { it.isNotBlank() }.chunked(380).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(db.collection("notifications").document(id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "notifications")
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all operational dashboard records (rooms, tenants, rent obligations,
     * payments, expenses, notifications) so the owner can reset everything to 0 / ₹0 for a
     * clean demo or client handover. Keeps owner profile, co-admins, settings, and audit logs.
     */
    suspend fun resetAllDashboardData(): Result<Int> {
        var currentCol = "rooms"
        return try {
            val (_, email) = requirePrimaryOwner()
            val collections = listOf(
                "rent_obligations",
                "payments",
                "tenants",
                "rooms",
                "expenses",
                "notifications",
            )
            var totalDeleted = 0
            for (col in collections) {
                currentCol = col
                val snap = db.collection(col).get().await()
                val refs = snap.documents.map { it.reference }
                refs.chunked(380).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { ref -> batch.delete(ref) }
                    batch.commit().await()
                    totalDeleted += chunk.size
                }
            }
            val auditBatch = db.batch()
            addAuditToBatch(
                auditBatch,
                "DASHBOARD_RESET",
                "system",
                "all_operational_data",
                "Owner cleared all dashboard data ($totalDeleted records removed) for clean 0/₹0 reset",
                email,
            )
            auditBatch.commit().await()
            Result.success(totalDeleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentCol)
            Result.failure(e)
        }
    }

    // --- Settings ---
    suspend fun updateSettings(
        defaultBillingCycle: BillingCycle,
        defaultDueDay: Long,
        customCategories: List<String>,
        reminderDaysBefore: Long,
        autoRemindersEnabled: Boolean,
        paymentAlertsEnabled: Boolean,
        overdueAlertsEnabled: Boolean,
        expenseAlertsEnabled: Boolean,
        propertyAddress: String,
        ownerPhone: String,
        ownerUpiId: String,
    ): Result<Unit> {
        val path = "settings/main"
        return try {
            val (_, email) = requirePrimaryOwner()
            val batch = db.batch()
            batch.update(
                db.collection("settings").document("main"),
                mapOf(
                    "defaultBillingCycle" to defaultBillingCycle.name,
                    "defaultDueDay" to defaultDueDay.coerceIn(1L, 31L),
                    "customCategories" to customCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30),
                    "reminderDaysBefore" to reminderDaysBefore.coerceIn(0L, 30L),
                    "autoRemindersEnabled" to autoRemindersEnabled,
                    "paymentAlertsEnabled" to paymentAlertsEnabled,
                    "overdueAlertsEnabled" to overdueAlertsEnabled,
                    "expenseAlertsEnabled" to expenseAlertsEnabled,
                    "propertyAddress" to propertyAddress.trim().take(400),
                    "ownerPhone" to ownerPhone.trim().take(30),
                    "ownerUpiId" to ownerUpiId.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            addAuditToBatch(batch, "SETTINGS_UPDATED", "settings", "main", "Updated property and notification settings", email)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAppMode(mode: AppMode): Result<Unit> {
        val path = "settings/main"
        return try {
            val (_, email) = requirePrimaryOwner()
            val ref = db.collection("settings").document("main")
            val snap = ref.get().await()
            val batch = db.batch()
            if (snap.exists()) {
                batch.update(
                    ref,
                    mapOf(
                        "appMode" to mode.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    ref,
                    mapOf(
                        "defaultBillingCycle" to BillingCycle.FIXED_DATE.name,
                        "defaultDueDay" to 5L,
                        "customCategories" to emptyList<String>(),
                        "reminderDaysBefore" to 3L,
                        "autoRemindersEnabled" to true,
                        "paymentAlertsEnabled" to true,
                        "overdueAlertsEnabled" to true,
                        "expenseAlertsEnabled" to true,
                        "currencySymbol" to AdminConfig.CURRENCY_SYMBOL,
                        "timezone" to AdminConfig.TIMEZONE_ID,
                        "propertyName" to AdminConfig.PROPERTY_NAME,
                        "propertyBengaliName" to AdminConfig.PROPERTY_BENGALI_NAME,
                        "appMode" to mode.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            addAuditToBatch(
                batch,
                "APP_MODE_CHANGED",
                "settings",
                "main",
                "Primary owner switched app mode to ${mode.label} (${mode.name})",
                email,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun addAuditToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        actorEmail: String,
    ) {
        val ref = db.collection("audit_logs").document()
        batch.set(
            ref,
            mapOf(
                "action" to action.take(80),
                "entityType" to entityType.take(60),
                "entityId" to entityId.take(128),
                "summary" to summary.take(500),
                "actorEmail" to actorEmail,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
    }
}
