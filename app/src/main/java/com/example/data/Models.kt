package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object AdminConfig {
    const val AUTHORIZED_EMAIL = "dipayannaskar094@gmail.com"
    const val PROPERTY_NAME = "RAM BHAVAN"
    const val PROPERTY_BENGALI_NAME = "রাম ভবন"
    const val PROPERTY_OWNER_NAME = "Ram Kali"
    const val PROPERTY_OWNER_BENGALI_NAME = "রাম কলি"
    const val TIMEZONE_ID = "Asia/Kolkata"
    const val CURRENCY_SYMBOL = "₹"

    val DEFAULT_EXPENSE_CATEGORIES = listOf(
        "Electricity Bill",
        "Water Bill",
        "Cleaning",
        "Repair and Maintenance",
        "Plumbing",
        "Painting",
        "Security",
        "Staff Salary",
        "Internet",
        "Municipal Tax",
        "Other Expenses",
    )

    val ID_TYPES = listOf(
        "Aadhaar",
        "Voter ID",
        "PAN Card",
        "Driving License",
        "Passport",
        "Other",
    )
}

enum class RoomOccupancyStatus(val label: String) {
    OCCUPIED("Occupied"),
    VACANT("Vacant"),
    MAINTENANCE("Maintenance");

    companion object {
        fun fromRaw(raw: String?): RoomOccupancyStatus =
            entries.firstOrNull { it.name == raw } ?: VACANT
    }
}

enum class BillingCycle(val label: String, val shortLabel: String) {
    ANNIVERSARY("Anniversary-based (Move-in date)", "Anniversary"),
    FIXED_DATE("Fixed-date (Monthly day)", "Fixed Date");

    companion object {
        fun fromRaw(raw: String?): BillingCycle =
            entries.firstOrNull { it.name == raw } ?: FIXED_DATE
    }
}

enum class TenantStatus(val label: String) {
    ACTIVE("Active"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String?): TenantStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class RentStatus(val label: String) {
    PAID("PAID"),
    PENDING("PENDING"),
    OVERDUE("OVERDUE"),
    PARTIALLY_PAID("PARTIALLY PAID");

    companion object {
        fun fromRaw(raw: String?): RentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK_TRANSFER("Bank Transfer"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class PaymentRecordStatus(val label: String) {
    RECORDED("Recorded"),
    CORRECTED("Corrected");

    companion object {
        fun fromRaw(raw: String?): PaymentRecordStatus =
            entries.firstOrNull { it.name == raw } ?: RECORDED
    }
}

enum class NotificationType(val label: String) {
    UPCOMING_DUE("Upcoming Due"),
    OVERDUE("Overdue"),
    MULTI_OVERDUE("Multiple Overdue"),
    PAYMENT_RECEIVED("Payment Received"),
    NEW_EXPENSE("New Expense"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class AppMode(val label: String) {
    DEMO("Demo Mode"),
    CLIENT("Client Mode");

    companion object {
        fun fromRaw(raw: String?): AppMode =
            entries.firstOrNull { it.name == raw } ?: CLIENT
    }
}

@Keep
@IgnoreExtraProperties
data class AdminProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val propertyName: String = AdminConfig.PROPERTY_NAME,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CoAdmin(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val addedByEmail: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PropertyInfo(
    @DocumentId val id: String = "",
    val name: String = AdminConfig.PROPERTY_NAME,
    val bengaliName: String = AdminConfig.PROPERTY_BENGALI_NAME,
    val address: String = "",
    val totalFloors: Long = 3L,
    val ownerName: String = "",
    val phone: String = "",
    val upiId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Room(
    @DocumentId val id: String = "",
    val roomNumber: String = "",
    val floor: Long = 0L,
    val monthlyRent: Double = 0.0,
    val occupancyStatus: String = RoomOccupancyStatus.VACANT.name,
    val currentTenantId: String? = null,
    val currentTenantName: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: RoomOccupancyStatus get() = RoomOccupancyStatus.fromRaw(occupancyStatus)
}

@Keep
@IgnoreExtraProperties
data class Tenant(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val idType: String = "Aadhaar",
    val maskedAadhaar: String? = null,
    val roomId: String = "",
    val roomNumber: String = "",
    val monthlyRent: Double = 0.0,
    val securityDeposit: Double = 0.0,
    val moveInDate: String = "",
    val dueDay: Long = 5L,
    val billingCycle: String = BillingCycle.FIXED_DATE.name,
    val status: String = TenantStatus.ACTIVE.name,
    val moveOutDate: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val billingCycleEnum: BillingCycle get() = BillingCycle.fromRaw(billingCycle)
    val statusEnum: TenantStatus get() = TenantStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RentObligation(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val tenantName: String = "",
    val roomId: String = "",
    val roomNumber: String = "",
    val billingMonth: String = "",
    val dueDate: String = "",
    val amountDue: Double = 0.0,
    val amountPaid: Double = 0.0,
    val status: String = RentStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val remainingAmount: Double get() = (amountDue - amountPaid).coerceAtLeast(0.0)
    val statusEnum: RentStatus get() = RentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val obligationId: String = "",
    val tenantId: String = "",
    val tenantName: String = "",
    val roomId: String = "",
    val roomNumber: String = "",
    val billingMonth: String = "",
    val amountPaid: Double = 0.0,
    val paymentDate: String = "",
    val paymentMethod: String = PaymentMethod.UPI.name,
    val transactionRef: String? = null,
    val receiptNumber: String = "",
    val status: String = PaymentRecordStatus.RECORDED.name,
    val correctionNote: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val statusEnum: PaymentRecordStatus get() = PaymentRecordStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "Other Expenses",
    val amount: Double = 0.0,
    val date: String = "",
    val monthKey: String = "",
    val propertyName: String = AdminConfig.PROPERTY_NAME,
    val roomNumber: String? = null,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val vendorName: String? = null,
    val description: String? = null,
    val receiptUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = NotificationType.SYSTEM.name,
    val relatedId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val typeEnum: NotificationType get() = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val defaultBillingCycle: String = BillingCycle.FIXED_DATE.name,
    val defaultDueDay: Long = 5L,
    val customCategories: List<String> = emptyList(),
    val reminderDaysBefore: Long = 3L,
    val autoRemindersEnabled: Boolean = true,
    val paymentAlertsEnabled: Boolean = true,
    val overdueAlertsEnabled: Boolean = true,
    val expenseAlertsEnabled: Boolean = true,
    val currencySymbol: String = AdminConfig.CURRENCY_SYMBOL,
    val timezone: String = AdminConfig.TIMEZONE_ID,
    val propertyName: String = AdminConfig.PROPERTY_NAME,
    val propertyBengaliName: String = AdminConfig.PROPERTY_BENGALI_NAME,
    val propertyAddress: String? = null,
    val ownerPhone: String? = null,
    val ownerUpiId: String? = null,
    val appMode: String = AppMode.CLIENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val appModeEnum: AppMode get() = AppMode.fromRaw(appMode)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val actorEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
