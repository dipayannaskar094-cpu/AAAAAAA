package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminConfig
import com.example.data.AppMode
import com.example.data.AppSettings
import com.example.data.AuditLog
import com.example.data.BillingCycle
import com.example.data.CoAdmin
import com.example.data.Expense
import com.example.data.NotificationItem
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.RamBhavanRepository
import com.example.data.RentObligation
import com.example.data.RentStatus
import com.example.data.Room
import com.example.data.RoomOccupancyStatus
import com.example.data.Tenant
import com.example.data.TenantStatus
import com.example.data.UiState
import com.example.data.friendlyFirestoreMessage
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MonthlySummary(
    val monthKey: String,
    val expectedRent: Double,
    val collectedRent: Double,
    val outstandingRent: Double,
    val totalExpenses: Double,
    val netProfit: Double,
    val collectionPercent: Float,
)

data class OverdueTenantSummary(
    val tenant: Tenant,
    val overdueObligations: List<RentObligation>,
    val totalOutstanding: Double,
    val maxOverdueDays: Int,
)

data class UpcomingDueItem(
    val obligation: RentObligation,
    val daysUntilDue: Int,
)

data class DashboardMetrics(
    val totalTenants: Int,
    val totalRooms: Int,
    val occupiedRooms: Int,
    val vacantRooms: Int,
    val maintenanceRooms: Int,
    val selectedMonthSummary: MonthlySummary,
    val last6Months: List<MonthlySummary>,
    val expenseByCategory: List<Pair<String, Double>>,
    val recentPayments: List<PaymentRecord>,
    val recentExpenses: List<Expense>,
    val overdueTenants: List<OverdueTenantSummary>,
    val totalOverdueAmount: Double = 0.0,
    val overdueObligationsCount: Int = 0,
    val upcomingDues: List<UpcomingDueItem> = emptyList(),
    val totalUpcomingAmount: Double = 0.0,
    val nextUpcomingDueDate: String? = null,
    val nextUpcomingDueAmount: Double = 0.0,
    val unreadNotifications: Int,
)

class RamBhavanViewModel(
    private val repository: RamBhavanRepository,
    val adminUid: String,
    val adminEmail: String,
    val adminDisplayName: String,
    val isPrimaryOwner: Boolean = adminEmail.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true),
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(Formatters.currentMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error in $tag", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val roomsState: StateFlow<UiState<List<Room>>> = repository.observeRooms().toUiState("rooms")
    val tenantsState: StateFlow<UiState<List<Tenant>>> = repository.observeTenants().toUiState("tenants")
    val obligationsState: StateFlow<UiState<List<RentObligation>>> = repository.observeObligations().toUiState("obligations")
    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> = repository.observePayments().toUiState("payments")
    val expensesState: StateFlow<UiState<List<Expense>>> = repository.observeExpenses().toUiState("expenses")
    val notificationsState: StateFlow<UiState<List<NotificationItem>>> = repository.observeNotifications().toUiState("notifications")
    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = repository.observeAuditLogs().toUiState("audit_logs")
    val settingsState: StateFlow<UiState<AppSettings?>> = repository.observeSettings().toUiState("settings")
    val appMode: StateFlow<AppMode> = settingsState
        .map { state -> (state as? UiState.Success)?.data?.appModeEnum ?: AppMode.CLIENT }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppMode.CLIENT)
    val demoZeroMode: StateFlow<Boolean> = appMode
        .map { it == AppMode.DEMO }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)
    val coAdminsState: StateFlow<UiState<List<CoAdmin>>> =
        if (isPrimaryOwner) repository.observeCoAdmins().toUiState("co_admins")
        else flowOf<List<CoAdmin>>(emptyList()).toUiState("co_admins")

    val allExpenseCategories: StateFlow<List<String>> = settingsState
        .map { state ->
            val custom = (state as? UiState.Success)?.data?.customCategories ?: emptyList()
            (AdminConfig.DEFAULT_EXPENSE_CATEGORIES + custom).distinct()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminConfig.DEFAULT_EXPENSE_CATEGORIES)

    val dashboardState: StateFlow<UiState<DashboardMetrics>> = combine(
        roomsState,
        tenantsState,
        obligationsState,
        paymentsState,
        combine(expensesState, notificationsState, selectedMonth) { exp, notif, month ->
            Triple(exp, notif, month)
        },
    ) { roomsS, tenantsS, obligationsS, paymentsS, nested ->
        val (expensesS, notificationsS, monthKey) = nested

        val error = listOf(roomsS, tenantsS, obligationsS, paymentsS, expensesS, notificationsS)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
        if (error != null) return@combine UiState.Error(error.message)

        if (roomsS !is UiState.Success ||
            tenantsS !is UiState.Success ||
            obligationsS !is UiState.Success ||
            paymentsS !is UiState.Success ||
            expensesS !is UiState.Success ||
            notificationsS !is UiState.Success
        ) {
            return@combine UiState.Loading
        }

        val rooms = roomsS.data
        val tenants = tenantsS.data
        val obligations = obligationsS.data
        val payments = paymentsS.data
        val expenses = expensesS.data
        val notifications = notificationsS.data

        val activeTenants = tenants.filter { it.statusEnum == TenantStatus.ACTIVE }
        val occupied = rooms.count { it.statusEnum == RoomOccupancyStatus.OCCUPIED }
        val vacant = rooms.count { it.statusEnum == RoomOccupancyStatus.VACANT }
        val maintenance = rooms.count { it.statusEnum == RoomOccupancyStatus.MAINTENANCE }

        val monthSummary = computeMonthlySummary(monthKey, activeTenants, obligations, payments, expenses)

        val trendMonths = (-5..0).map { offset ->
            val mk = Formatters.shiftMonth(monthKey, offset)
            computeMonthlySummary(mk, activeTenants, obligations, payments, expenses)
        }

        val categoryBreakdown = expenses
            .filter { it.monthKey == monthKey }
            .groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val today = Formatters.todayIso()
        val overdueObligations = obligations.filter { ob ->
            ob.remainingAmount > 0.01 &&
                (Formatters.effectiveStatus(ob.amountDue, ob.amountPaid, ob.dueDate, today) == RentStatus.OVERDUE || ob.dueDate < today)
        }
        val overdueIds = overdueObligations.map { it.id }.toSet()
        val totalOverdueAmount = overdueObligations.sumOf { it.remainingAmount }

        val overdueByTenant = overdueObligations
            .groupBy { it.tenantId }
            .mapNotNull { (tid, obs) ->
                val tenant = tenants.find { it.id == tid } ?: return@mapNotNull null
                val totalDue = obs.sumOf { it.remainingAmount }
                if (totalDue <= 0.01) return@mapNotNull null
                val maxDays = obs.maxOfOrNull { Formatters.overdueDays(it.dueDate, today) } ?: 0
                OverdueTenantSummary(
                    tenant = tenant,
                    overdueObligations = obs.sortedBy { it.billingMonth },
                    totalOutstanding = totalDue,
                    maxOverdueDays = maxDays,
                )
            }
            .sortedByDescending { it.totalOutstanding }

        val upcomingList = obligations
            .filter { ob -> ob.remainingAmount > 0.01 && ob.id !in overdueIds }
            .sortedWith(compareBy<RentObligation> { it.dueDate }.thenBy { it.roomNumber })
            .map { ob ->
                UpcomingDueItem(
                    obligation = ob,
                    daysUntilDue = Formatters.daysBetween(today, ob.dueDate).coerceAtLeast(0),
                )
            }
        val totalUpcomingAmount = upcomingList.sumOf { it.obligation.remainingAmount }
        val nextUpcomingDate = upcomingList.firstOrNull()?.obligation?.dueDate
        val nextUpcomingAmount = if (nextUpcomingDate != null) {
            upcomingList.filter { it.obligation.dueDate == nextUpcomingDate }
                .sumOf { it.obligation.remainingAmount }
        } else 0.0

        UiState.Success(
            DashboardMetrics(
                totalTenants = activeTenants.size,
                totalRooms = rooms.size,
                occupiedRooms = occupied,
                vacantRooms = vacant,
                maintenanceRooms = maintenance,
                selectedMonthSummary = monthSummary,
                last6Months = trendMonths,
                expenseByCategory = categoryBreakdown,
                recentPayments = payments.take(5),
                recentExpenses = expenses.take(5),
                overdueTenants = overdueByTenant,
                totalOverdueAmount = totalOverdueAmount,
                overdueObligationsCount = overdueObligations.size,
                upcomingDues = upcomingList,
                totalUpcomingAmount = totalUpcomingAmount,
                nextUpcomingDueDate = nextUpcomingDate,
                nextUpcomingDueAmount = nextUpcomingAmount,
                unreadNotifications = notifications.count { !it.read },
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureAdminAndSettings(adminDisplayName)
        }
    }

    fun selectMonth(monthKey: String) {
        _selectedMonth.value = monthKey
    }

    fun shiftSelectedMonth(delta: Int) {
        _selectedMonth.value = Formatters.shiftMonth(_selectedMonth.value, delta)
    }

    fun setAppMode(mode: AppMode, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateAppMode(mode)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit(
                    if (mode == AppMode.DEMO) {
                        "Demo / Test Mode active — dashboard updates live as you add data. Reset to 0 is unlocked in Settings."
                    } else {
                        "Client Mode active & locked — only ${AdminConfig.AUTHORIZED_EMAIL} can delete records, change modes, or reset data."
                    }
                )
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not switch app mode.")
                onComplete(false)
            }
        }
    }

    fun syncMonthlyRentLedger() {
        val tenants = (tenantsState.value as? UiState.Success)?.data ?: return
        val obs = (obligationsState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.ensureMonthlyObligations(tenants, obs, _selectedMonth.value)
            _isBusy.value = false
            res.onSuccess { created ->
                if (created > 0) {
                    _messages.tryEmit("Generated $created pending rent ledger record(s).")
                } else {
                    _messages.tryEmit("Rent ledger is up to date for ${Formatters.monthLabel(_selectedMonth.value)}.")
                }
            }.onFailure { err ->
                _messages.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun saveRoom(
        existingRoomId: String?,
        roomNumber: String,
        floor: Long,
        monthlyRent: Double,
        status: RoomOccupancyStatus,
        notes: String?,
        existingOccupiedTenantId: String? = null,
        existingOccupiedTenantName: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveRoom(
                existingRoomId, roomNumber, floor, monthlyRent, status, notes,
                existingOccupiedTenantId, existingOccupiedTenantName,
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit(if (existingRoomId == null) "Room $roomNumber added." else "Room $roomNumber updated.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not save room.")
                onComplete(false)
            }
        }
    }

    fun deleteVacantRoom(room: Room, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteVacantRoom(room)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Room ${room.roomNumber} deleted.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not delete room.")
                onComplete(false)
            }
        }
    }

    fun addTenant(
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
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addTenantAndAssignRoom(
                fullName, phoneNumber, idType, maskedAadhaar, room,
                monthlyRent, securityDeposit, moveInDate, dueDay, billingCycle, notes,
                openingPendingMonths, openingPendingAmountPerMonth,
            )
            _isBusy.value = false
            res.onSuccess {
                val extra = if (openingPendingMonths > 0) " ($openingPendingMonths pending month(s) added)" else ""
                _messages.tryEmit("$fullName assigned to Room ${room.roomNumber}$extra.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not add tenant.")
                onComplete(false)
            }
        }
    }

    fun updateTenant(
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
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateTenant(
                tenant, fullName, phoneNumber, idType, maskedAadhaar,
                monthlyRent, securityDeposit, moveInDate, dueDay, billingCycle, notes,
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Updated profile for $fullName.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not update tenant.")
                onComplete(false)
            }
        }
    }

    fun archiveTenant(tenant: Tenant, moveOutDate: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.archiveTenant(tenant, moveOutDate)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("${tenant.fullName} archived. Room ${tenant.roomNumber} is now vacant.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not archive tenant.")
                onComplete(false)
            }
        }
    }

    fun deleteTenant(tenant: Tenant, obligationIds: List<String>, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTenantPermanently(tenant, obligationIds)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("${tenant.fullName} permanently deleted.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not delete tenant.")
                onComplete(false)
            }
        }
    }

    fun recordPayment(
        obligation: RentObligation,
        amountPaid: Double,
        paymentDate: String,
        paymentMethod: PaymentMethod,
        transactionRef: String?,
        notes: String?,
        idempotencyKey: String,
        onSuccess: (PaymentRecord) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordPayment(
                obligation, amountPaid, paymentDate, paymentMethod, transactionRef, notes, idempotencyKey,
            )
            _isBusy.value = false
            res.onSuccess { record ->
                _messages.tryEmit("Payment recorded! Receipt ${record.receiptNumber}")
                onSuccess(record)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not record payment.")
            }
        }
    }

    fun correctPayment(
        payment: PaymentRecord,
        paymentMethod: PaymentMethod,
        transactionRef: String,
        correctionNote: String,
        notes: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.correctPaymentMetadata(payment, paymentMethod, transactionRef, correctionNote, notes)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Payment correction logged for ${payment.receiptNumber}.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not update payment.")
                onComplete(false)
            }
        }
    }

    fun saveExpense(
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
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveExpense(
                existingExpenseId, title, category, amount, date, roomNumber,
                paymentMethod, vendorName, description, receiptUri,
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit(if (existingExpenseId == null) "Expense added." else "Expense updated.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not save expense.")
                onComplete(false)
            }
        }
    }

    fun deleteExpense(expense: Expense, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteExpense(expense)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Expense deleted.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not delete expense.")
                onComplete(false)
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead(ids: List<String>) {
        viewModelScope.launch { repository.markAllNotificationsRead(ids) }
    }

    fun clearAllNotifications(ids: List<String>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.clearAllNotifications(ids)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("All notifications cleared.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not clear notifications.")
            }
        }
    }

    fun deletePayment(payment: PaymentRecord, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deletePayment(payment)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Payment ${payment.receiptNumber} deleted.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not delete payment.")
                onComplete(false)
            }
        }
    }

    fun resetAllDashboardData(onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resetAllDashboardData()
            _isBusy.value = false
            res.onSuccess { deleted ->
                _messages.tryEmit("Dashboard reset complete! Cleared $deleted record(s). All metrics are now 0.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not clear dashboard data.")
                onComplete(false)
            }
        }
    }

    fun updateSettings(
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
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateSettings(
                defaultBillingCycle, defaultDueDay, customCategories, reminderDaysBefore,
                autoRemindersEnabled, paymentAlertsEnabled, overdueAlertsEnabled, expenseAlertsEnabled,
                propertyAddress, ownerPhone, ownerUpiId,
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Settings saved.")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not save settings.")
                onComplete(false)
            }
        }
    }

    fun addCoAdmin(email: String, displayName: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addCoAdmin(email, displayName)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Co-admin added: ${email.trim().lowercase()}")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not add co-admin.")
                onComplete(false)
            }
        }
    }

    fun removeCoAdmin(coAdmin: CoAdmin, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.removeCoAdmin(coAdmin)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Removed co-admin: ${coAdmin.email}")
                onComplete(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not remove co-admin.")
                onComplete(false)
            }
        }
    }

    fun computePeriodSummary(monthKeys: List<String>): MonthlySummary {
        val activeTenants = (tenantsState.value as? UiState.Success)?.data
            ?.filter { it.statusEnum == TenantStatus.ACTIVE } ?: emptyList()
        val obligations = (obligationsState.value as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        val expenses = (expensesState.value as? UiState.Success)?.data ?: emptyList()

        val summaries = monthKeys.map { mk ->
            computeMonthlySummary(mk, activeTenants, obligations, payments, expenses)
        }
        val expected = summaries.sumOf { it.expectedRent }
        val collected = summaries.sumOf { it.collectedRent }
        val outstanding = summaries.sumOf { it.outstandingRent }
        val expTotal = summaries.sumOf { it.totalExpenses }
        val net = collected - expTotal
        val pct = if (expected > 0.0) ((collected / expected) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
        return MonthlySummary(
            monthKey = if (monthKeys.size == 1) monthKeys.first() else "${monthKeys.first()} to ${monthKeys.last()}",
            expectedRent = expected,
            collectedRent = collected,
            outstandingRent = outstanding,
            totalExpenses = expTotal,
            netProfit = net,
            collectionPercent = pct,
        )
    }

    private fun computeMonthlySummary(
        monthKey: String,
        activeTenants: List<Tenant>,
        obligations: List<RentObligation>,
        payments: List<PaymentRecord>,
        expenses: List<Expense>,
    ): MonthlySummary {
        val monthObs = obligations.filter { it.billingMonth == monthKey }
        val obTenantIds = monthObs.map { it.tenantId }.toSet()
        // Include active tenants whose first billable month has already arrived even if ledger isn't synced yet,
        // without fabricating phantom dues during a newly added tenant's move-in month.
        val ungeneratedExpected = activeTenants
            .filter { t ->
                t.id !in obTenantIds &&
                    t.moveInDate.length >= 7 &&
                    Formatters.computeFirstDueDate(t.moveInDate, t.billingCycleEnum, t.dueDay.toInt()).first <= monthKey
            }
            .sumOf { it.monthlyRent }
        val expected = monthObs.sumOf { it.amountDue } + ungeneratedExpected
        // Strictly actual rent payments received during the selected month (never unpaid rent or security deposits!)
        val collected = payments
            .filter { it.paymentDate.take(7) == monthKey }
            .sumOf { it.amountPaid }
        val outstanding = monthObs.sumOf { it.remainingAmount } + ungeneratedExpected
        val totalExpenses = expenses
            .filter { it.monthKey == monthKey }
            .sumOf { it.amount }
        val net = collected - totalExpenses
        val pct = if (expected > 0.0) ((collected / expected) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
        return MonthlySummary(monthKey, expected, collected, outstanding, totalExpenses, net, pct)
    }

    private companion object {
        const val TAG = "RamBhavanVM"
    }
}
