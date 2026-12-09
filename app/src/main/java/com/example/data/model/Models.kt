package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BusinessType(val label: String) {
    INTERIOR("Interior Contractor"),
    PARLOUR("Beauty Parlour"),
    CUSTOM("Custom Shop / Business");

    companion object {
        fun fromRaw(raw: String): BusinessType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class WorkStatus(val label: String) {
    CONFIRMED("Confirmed"),
    HOLD("Hold"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): WorkStatus =
            entries.firstOrNull { it.name == raw } ?: CONFIRMED
    }
}

enum class PaymentDirection(val label: String) {
    INCOMING("Incoming"),
    OUTGOING("Outgoing");

    companion object {
        fun fromRaw(raw: String): PaymentDirection =
            entries.firstOrNull { it.name == raw } ?: INCOMING
    }
}

enum class PaymentPartyType(val label: String) {
    CLIENT("Client"),
    VENDOR("Vendor"),
    BOOKING("Parlour Booking"),
    APPOINTMENT("Appointment"),
    STUDENT("Academy Student"),
    STAFF("Staff / Payout"),
    EXPENSE("Shop Expense");

    companion object {
        fun fromRaw(raw: String): PaymentPartyType =
            entries.firstOrNull { it.name == raw } ?: CLIENT
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank");

    companion object {
        fun fromRaw(raw: String): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

object DomainPresets {
    val INTERIOR_WORK_TYPES = listOf(
        "False Ceiling",
        "PVC",
        "Electrical",
        "Interior Contracting",
        "Painting",
        "Carpentry",
        "Modular Kitchen",
        "Flooring & Tile",
        "Other"
    )

    val PARLOUR_SERVICE_TYPES = listOf(
        "Bridal Makeup",
        "Party Makeup",
        "Hair",
        "Skin / Facial",
        "Mehndi",
        "Nail Art",
        "Waxing & Threading",
        "Spa & Package",
        "Other"
    )

    val PARLOUR_COURSE_TYPES = listOf(
        "Beauty Training Course",
        "Makeup Training Course",
        "Hair Training Course",
        "Skin Training Course",
        "Nail Art Training Course",
        "Mehndi Training Course",
        "Complete Parlour Diploma",
        "Other"
    )

    val APPOINTMENT_TIME_SLOTS = listOf(
        "09:30 AM",
        "10:30 AM",
        "11:30 AM",
        "12:30 PM",
        "02:00 PM",
        "03:30 PM",
        "05:00 PM",
        "06:30 PM",
        "07:30 PM"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phoneNumber: String = "",
    val recoveryEmail: String = "",
    val pinSalt: String = "",
    val pinHash: String = "",
    val pinLength: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = BusinessType.INTERIOR.name,
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val tagline: String = "",
    val preset: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val businessType: BusinessType
        get() = BusinessType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class ClientRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val phone: String = "",
    val workType: String = "Interior Contracting",
    val workDescription: String = "",
    val workDate: String = "",
    val totalAmount: Double = 0.0,
    val extraAmount: Double = 0.0,
    val extraItemsSummary: String = "",
    val receivedAmount: Double = 0.0,
    val status: String = WorkStatus.CONFIRMED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val grandTotal: Double
        get() = totalAmount + extraAmount

    @get:Exclude
    val balanceDue: Double
        get() = (grandTotal - receivedAmount).coerceAtLeast(0.0)

    @get:Exclude
    val workStatus: WorkStatus
        get() = WorkStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class VendorRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val phone: String = "",
    val specialty: String = "Interior Contracting",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VendorProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val vendorId: String = "",
    val vendorName: String = "",
    val vendorPhone: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val workType: String = "Interior Contracting",
    val workNote: String = "",
    val assignedDate: String = "",
    val assignedValue: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = WorkStatus.CONFIRMED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val balanceRemaining: Double
        get() = (assignedValue - paidAmount).coerceAtLeast(0.0)

    @get:Exclude
    val workStatus: WorkStatus
        get() = WorkStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val direction: String = PaymentDirection.INCOMING.name,
    val partyType: String = PaymentPartyType.CLIENT.name,
    val partyId: String = "",
    val partyName: String = "",
    val projectRef: String = "",
    val paymentDate: String = "",
    val amount: Double = 0.0,
    val paymentMode: String = PaymentMode.UPI.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val paymentDirection: PaymentDirection
        get() = PaymentDirection.fromRaw(direction)

    @get:Exclude
    val paymentPartyType: PaymentPartyType
        get() = PaymentPartyType.fromRaw(partyType)

    @get:Exclude
    val mode: PaymentMode
        get() = PaymentMode.fromRaw(paymentMode)
}

@Keep
@IgnoreExtraProperties
data class ParlourBooking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val clientName: String = "",
    val phone: String = "",
    val serviceType: String = "Bridal Makeup",
    val service: String = "",
    val bookingDate: String = "",
    val totalAmount: Double = 0.0,
    val extraAmount: Double = 0.0,
    val extraItemsSummary: String = "",
    val paidAmount: Double = 0.0,
    val status: String = WorkStatus.CONFIRMED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val grandTotal: Double
        get() = totalAmount + extraAmount

    @get:Exclude
    val balanceDue: Double
        get() = (grandTotal - paidAmount).coerceAtLeast(0.0)

    @get:Exclude
    val workStatus: WorkStatus
        get() = WorkStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ParlourAppointment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val clientName: String = "",
    val phone: String = "",
    val serviceType: String = "Skin / Facial",
    val service: String = "",
    val appointmentDate: String = "",
    val appointmentDay: String = "",
    val timeSlot: String = "11:30 AM",
    val totalAmount: Double = 0.0,
    val extraAmount: Double = 0.0,
    val extraItemsSummary: String = "",
    val paidAmount: Double = 0.0,
    val status: String = WorkStatus.CONFIRMED.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val grandTotal: Double
        get() = totalAmount + extraAmount

    @get:Exclude
    val balanceDue: Double
        get() = (grandTotal - paidAmount).coerceAtLeast(0.0)

    @get:Exclude
    val workStatus: WorkStatus
        get() = WorkStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ParlourStudent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val studentName: String = "",
    val phone: String = "",
    val courseType: String = "Beauty Training Course",
    val course: String = "",
    val enrollmentDate: String = "",
    val totalFee: Double = 0.0,
    val extraAmount: Double = 0.0,
    val extraItemsSummary: String = "",
    val paidAmount: Double = 0.0,
    val status: String = WorkStatus.CONFIRMED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val grandTotal: Double
        get() = totalFee + extraAmount

    @get:Exclude
    val balanceDue: Double
        get() = (grandTotal - paidAmount).coerceAtLeast(0.0)

    @get:Exclude
    val workStatus: WorkStatus
        get() = WorkStatus.fromRaw(status)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MonthlyBreakdown(
    val monthNumber: Int, // 1..12
    val shortName: String,
    val fullName: String,
    val workValue: Double,
    val receivedAmount: Double,
    val paidOutAmount: Double,
    val netProfit: Double
)

data class DashboardMetrics(
    val selectedYear: Int,
    val selectedMonth: Int, // 0 = All Months, 1..12 = Jan..Dec
    val yearTotalWorkValue: Double = 0.0,
    val selectedMonthIncome: Double = 0.0,
    val totalReceivedFromClients: Double = 0.0,
    val totalClientPendingBalance: Double = 0.0,
    val totalPaidToVendors: Double = 0.0,
    val totalVendorBalanceDue: Double = 0.0,
    val netProfit: Double = 0.0,
    val excludedHoldOrCancelledCount: Int = 0,
    val monthlyBreakdown: List<MonthlyBreakdown> = emptyList()
)
