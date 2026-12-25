package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class AppMode { STUDENT, OWNER }

enum class ImageGroup { HERO, SNACKS, MEALS, BEVERAGES }

enum class CustomerType(val displayLabel: String) {
    STUDENT("Student"),
    FACULTY_STAFF("Faculty / Staff"),
    VISITOR("Visitor"),
}

enum class PaymentMethod { PAYTM_UPI }

enum class PaymentApp(val displayName: String, val packageHint: String) {
    GPAY("Google Pay", "com.google.android.apps.nbu.paisa.user"),
    PHONEPE("PhonePe", "com.phonepe.app"),
    PAYTM("Paytm", "net.one97.paytm"),
    BHIM("BHIM", "in.org.npci.upiapp"),
}

// Separate State Machines (Section 17)
enum class CheckoutState {
    CREATED,
    CART_VALIDATED,
    SLOT_RESERVED,
    CUSTOMER_DETAILS_COMPLETED,
    PAYMENT_INITIATED,
    COMPLETED,
    EXPIRED,
    CANCELLED,
}

enum class PaymentState {
    SUSPICIOUS,
    UNVERIFIED,
    CONFIRMED,
}

enum class EvidenceState {
    NOT_SUBMITTED,
    UPLOADING,
    RECEIVED,
    QUEUED,
    ANALYZING,
    ANALYSIS_COMPLETED,
    MANUAL_REVIEW_REQUIRED,
    ANALYSIS_FAILED,
    SUPERSEDED,
}

enum class PaymentDecision {
    AWAITING_RECONCILIATION,
    HOLD_FOR_REVIEW,
    CLARIFICATION_REQUIRED,
    DUPLICATE_CLAIM_REVIEW,
    VERIFIED_PAYMENT,
    RESCHEDULE_OR_REFUND_REVIEW,
}

enum class OrderStatus {
    SUBMITTED,
    ACCEPTED,
    PREPARING,
    PARTIALLY_PREPARED,
    READY,
    COLLECTED,
    DELAYED,
    REJECTED,
    RESCHEDULE_REQUIRED,
}

enum class RefundState { NONE, REQUESTED, AUTO_INITIATED, MANUAL_PENDING, COMPLETED }

enum class SlotStatus(val displayLabel: String) {
    OPEN("Accepting orders"),
    MANUALLY_PAUSED("Manually paused"),
    CLOSED("Closed"),
    EXPIRED("Expired"),
    HOLIDAY("Holiday"),
    TEMPORARILY_UNAVAILABLE("Temporarily unavailable"),
}

enum class WorkloadState(val displayLabel: String) {
    NORMAL("Normal"),
    INCREASED("Increased workload"),
    HIGH("High workload"),
    DELAY_EXPECTED("Preparation delay expected"),
    DELAYED("Delayed"),
    ESTIMATE_UNAVAILABLE("Workload estimate unavailable"),
}

enum class StaffRole(val displayLabel: String) {
    OWNER("Owner"),
    MANAGER("Manager"),
    KITCHEN_STAFF("Kitchen Staff"),
    PICKUP_STAFF("Pickup Staff"),
}

enum class UserRole { STUDENT, STAFF, OWNER }

data class SlotReservation(
    val reservationId: String,
    val slotId: String,
    val sessionId: String,
    val createdAtMs: Long,
    val expiresAtMs: Long,
    val active: Boolean = true,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Long =
        ((expiresAtMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
}

data class EvidenceScoreBreakdown(
    val amountPoints: Int,          // max 25
    val recipientPoints: Int,       // max 20
    val uniqueRefPoints: Int,       // max 20
    val timestampPoints: Int,       // max 15
    val noReusePoints: Int,         // max 10
    val layoutPoints: Int,          // max 5
    val noVisualAnomalyPoints: Int, // max 5
) {
    val totalScore: Int
        get() = (amountPoints + recipientPoints + uniqueRefPoints +
            timestampPoints + noReusePoints + layoutPoints + noVisualAnomalyPoints)
            .coerceIn(0, 100)

    fun reviewBandLabel(): String = when {
        totalScore >= 90 -> "Strong evidence consistency"
        totalScore >= 65 -> "Additional review required"
        else -> "Evidence mismatch or insufficient evidence"
    }
}

data class CustomerIdentity(
    val customerType: CustomerType = CustomerType.STUDENT,
    val fullName: String = "",
    val mobileNumber: String = "",
    val email: String = "",
    val enrollmentNo: String = "",
    val studentIdNo: String = "",
    val course: String = "Computer Engineering",
    val semester: String = "",
) {
    fun validationError(): String? {
        if (fullName.trim().length < 2) return "Please enter your full name."
        if (customerType == CustomerType.STUDENT) {
            val digits = mobileNumber.filter(Char::isDigit)
            if (digits.length < 10) return "Students must enter a valid 10-digit mobile number."
            val cleanEmail = email.trim()
            if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                return "Students must enter a valid email address."
            }
            if (enrollmentNo.trim().isBlank()) return "Students must enter their enrollment number."
            if (studentIdNo.trim().isBlank()) return "Students must enter their student ID number."
        } else {
            val cleanEmail = email.trim()
            if (cleanEmail.isNotBlank() && (!cleanEmail.contains("@") || !cleanEmail.contains("."))) {
                return "Please enter a valid email address or leave it blank."
            }
        }
        return null
    }

    fun isValid(): Boolean = validationError() == null

    fun summarySubtitle(): String = when (customerType) {
        CustomerType.STUDENT -> buildString {
            append("Student")
            if (course.isNotBlank()) append(" · $course")
            if (semester.isNotBlank()) append(" · Sem $semester")
        }
        CustomerType.FACULTY_STAFF -> "Faculty / Staff"
        CustomerType.VISITOR -> "Visitor"
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val department: String = "Computer Engineering",
    val enrollmentNo: String = "",
    val phone: String = "",
    val savedDishIds: List<String> = emptyList(),
    val role: String = UserRole.STUDENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedRole(): UserRole =
        enumValues<UserRole>().firstOrNull { it.name == role } ?: UserRole.STUDENT
}

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val priceInr: Long = 0L,
    val prepMinutes: Long = 6L,
    val imageGroup: String = ImageGroup.SNACKS.name,
    val variantsJson: String = "",
    val vegetarian: Boolean = true,
    val jainAvailable: Boolean = false,
    val bestseller: Boolean = false,
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedImageGroup(): ImageGroup =
        enumValues<ImageGroup>().firstOrNull { it.name == imageGroup } ?: ImageGroup.SNACKS

    fun parsedVariants(): List<DishVariant> {
        if (variantsJson.isBlank()) return emptyList()
        return variantsJson.split(";").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val label = parts[0].trim()
                val delta = parts[1].trim().toIntOrNull() ?: 0
                if (label.isNotEmpty()) DishVariant(label, delta) else null
            } else null
        }
    }
}

data class DishVariant(
    val label: String,
    val priceDeltaInr: Int,
)

data class CartEntry(
    val key: String,
    val item: MenuItem,
    val variantLabel: String,
    val variantDeltaInr: Int,
    val addCheese: Boolean = false,
    val jainPrep: Boolean = false,
    val extraChutney: Boolean = false,
    val spiceLevel: String = "Medium",
    val quantity: Int = 1,
) {
    val unitPriceInr: Int
        get() = item.priceInr.toInt() +
            variantDeltaInr +
            (if (addCheese) 20 else 0) +
            (if (extraChutney) 10 else 0)

    val unitPricePaise: Long get() = unitPriceInr.toLong() * 100L
    val lineTotalInr: Int get() = unitPriceInr * quantity
    val lineTotalPaise: Long get() = unitPricePaise * quantity.toLong()

    fun customizationSummary(): String {
        val parts = mutableListOf<String>()
        if (variantLabel.isNotBlank() && variantLabel != "Regular" && variantLabel != "Oil") {
            parts.add(variantLabel)
        } else if (variantLabel == "Oil") {
            parts.add("Oil")
        }
        if (addCheese) parts.add("+Cheese")
        if (jainPrep) parts.add("Jain")
        if (extraChutney) parts.add("+Chutney")
        if (spiceLevel != "Medium") parts.add(spiceLevel)
        return parts.joinToString(" · ")
    }

    fun compactOrderLabel(): String {
        val custom = customizationSummary()
        return if (custom.isEmpty()) "${quantity}x ${item.name}"
        else "${quantity}x ${item.name} ($custom)"
    }
}

@Keep
@IgnoreExtraProperties
data class BreakSlot(
    @DocumentId val id: String = "",
    val department: String = "",
    val label: String = "",
    val windowText: String = "",
    val slotStatus: String = SlotStatus.OPEN.name,
    val sortOrder: Long = 0L,
    val leadTimeMinutes: Long = 10L,
    val isAdvanceEnabled: Boolean = true,
    val maxOrdersPerSlot: Int = 0, // 0 = unlimited; > 0 = enforced break slot cap
    val currentBookedCount: Int = 0,
    val autoCloseWhenFull: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): SlotStatus =
        enumValues<SlotStatus>().firstOrNull { it.name == slotStatus } ?: SlotStatus.OPEN

    fun remainingSlots(): Int? =
        if (maxOrdersPerSlot > 0) (maxOrdersPerSlot - currentBookedCount).coerceAtLeast(0) else null

    fun isFullyBooked(): Boolean =
        maxOrdersPerSlot > 0 && currentBookedCount >= maxOrdersPerSlot

    /**
     * Bookable when status is OPEN and (unlimited OR under the manager-configured slot cap).
     */
    fun bookable(): Boolean = parsedStatus() == SlotStatus.OPEN && !isFullyBooked()

    fun orderLimitLabel(): String = when {
        maxOrdersPerSlot <= 0 -> "Unlimited (∞)"
        isFullyBooked() -> "Fully booked"
        else -> "${remainingSlots()} slots left"
    }
}

@Keep
@IgnoreExtraProperties
data class CanteenOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val studentName: String = "",
    val customerType: String = CustomerType.STUDENT.name,
    val mobileNumber: String = "",
    val emailAddress: String = "",
    val enrollmentNo: String = "",
    val studentIdNo: String = "",
    val course: String = "",
    val semester: String = "",
    val department: String = "",
    val slotId: String = "",
    val slotLabel: String = "",
    val itemsSummary: String = "",
    val itemCount: Long = 1L,
    val totalAmountInr: Long = 0L,
    val totalAmountPaise: Long = 0L,
    val paymentMethod: String = PaymentMethod.PAYTM_UPI.name,
    val paymentApp: String = PaymentApp.GPAY.name,
    val utrReference: String = "",
    val receiptHash: String = "",
    val perceptualHash: String = "",
    val receiptMetaSummary: String = "",
    val metadataStatus: String = "UNAVAILABLE",
    val aiExtractedAmount: Long = 0L,
    val aiExtractedUtr: String = "",
    val aiExtractedRecipient: String = "",
    val aiExtractedTime: String = "",
    val aiExtractedStatus: String = "",
    val layerReceiptScore: Long = 0L,
    val evidenceConsistencyScore: Long = 0L,
    val layerImageRisk: String = "NOT_CHECKED",
    val layerDuplicateFlag: Boolean = false,
    val similarImageDetected: Boolean = false,
    val layerReconciled: Boolean = false,
    val merchantConfirmed: Boolean = false,
    val merchantRefId: String = "",
    val checkoutState: String = CheckoutState.COMPLETED.name,
    val evidenceState: String = EvidenceState.ANALYSIS_COMPLETED.name,
    val paymentState: String = PaymentState.UNVERIFIED.name,
    val decisionCode: String = PaymentDecision.AWAITING_RECONCILIATION.name,
    val reasonCodesJson: String = "[]",
    val verificationNotes: String = "",
    val reviewNotes: String = "",
    val analysisVersion: String = "1.0",
    val slotExpiredAtConfirmation: Boolean = false,
    val orderStatus: String = OrderStatus.SUBMITTED.name,
    val rejectionReason: String = "",
    val tokenCode: String = "",
    val pickupPin: String = "",
    val trackingLink: String = "",
    val refundState: String = RefundState.NONE.name,
    val refundReason: String = "",
    val refundReference: String = "",
    val rating: Long = 0L,
    val ratingNote: String = "",
    val preparedItemCount: Long = 0L,
    val isAdvanceOrder: Boolean = false,
    val collectedAtMs: Long = 0L,
    val collectedByStaff: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedCustomerType(): CustomerType =
        enumValues<CustomerType>().firstOrNull { it.name == customerType } ?: CustomerType.STUDENT

    fun parsedPaymentMethod(): PaymentMethod = PaymentMethod.PAYTM_UPI

    fun parsedPaymentApp(): PaymentApp =
        enumValues<PaymentApp>().firstOrNull { it.name == paymentApp } ?: PaymentApp.GPAY

    fun parsedPaymentState(): PaymentState =
        enumValues<PaymentState>().firstOrNull { it.name == paymentState } ?: PaymentState.UNVERIFIED

    fun parsedEvidenceState(): EvidenceState =
        enumValues<EvidenceState>().firstOrNull { it.name == evidenceState } ?: EvidenceState.NOT_SUBMITTED

    fun parsedDecision(): PaymentDecision =
        enumValues<PaymentDecision>().firstOrNull { it.name == decisionCode } ?: PaymentDecision.AWAITING_RECONCILIATION

    fun parsedOrderStatus(): OrderStatus =
        enumValues<OrderStatus>().firstOrNull { it.name == orderStatus } ?: OrderStatus.SUBMITTED

    fun parsedRefundState(): RefundState =
        enumValues<RefundState>().firstOrNull { it.name == refundState } ?: RefundState.NONE

    fun parsedReasonCodes(): List<String> = runCatching {
        val arr = JSONArray(reasonCodesJson)
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    fun effectiveTotalPaise(): Long =
        if (totalAmountPaise > 0L) totalAmountPaise else totalAmountInr * 100L

    fun isEligibleForKitchen(): Boolean =
        merchantConfirmed && parsedPaymentState() == PaymentState.CONFIRMED &&
            parsedOrderStatus() in listOf(
                OrderStatus.ACCEPTED,
                OrderStatus.PREPARING,
                OrderStatus.PARTIALLY_PREPARED,
                OrderStatus.READY,
                OrderStatus.DELAYED,
            )
}

@Keep
@IgnoreExtraProperties
data class MerchantSettings(
    @DocumentId val id: String = "",
    val canteenName: String = "Smart Canteen",
    val upiVpa: String = "susmartcanteen@paytm",
    val canteenOpen: Boolean = true,
    val announcement: String = "Order before your lecture ends. Unlimited advance pre-orders open.",
    val openingHours: String = "08:00 AM – 05:00 PM",
    val slotDurationMinutes: Long = 15L,
    val reservationExpiryMinutes: Long = 10L,
    val morningAdvanceOrderingEnabled: Boolean = true,
    val configuredStations: Int = 2,
    val activeStaffCount: Int = 3,
    val prepThroughputPerHour: Int = 0, // 0 = unmeasured -> ESTIMATE_UNAVAILABLE
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class BatchDishRequirement(
    val batchKey: String,
    val slotId: String,
    val slotLabel: String,
    val dishLabel: String,
    val totalQuantity: Int,
    val preparedQuantity: Int,
    val orderCount: Int,
) {
    val remainingQuantity: Int get() = (totalQuantity - preparedQuantity).coerceAtLeast(0)
    val completionPercent: Int
        get() = if (totalQuantity <= 0) 0 else ((preparedQuantity * 100) / totalQuantity).coerceIn(0, 100)
}

data class SlotDemandSummary(
    val slot: BreakSlot,
    val totalOrders: Int,
    val confirmedOrders: Int,
    val pendingPaymentOrders: Int,
    val totalFoodItems: Int,
    val itemsPrepared: Int,
    val itemsRemaining: Int,
    val ordersPrepared: Int,
    val ordersReady: Int,
    val ordersCollected: Int,
    val ordersDelayed: Int,
    val workloadState: WorkloadState,
    val workloadNote: String,
)

data class InventoryIngredient(
    val id: String,
    val name: String,
    val unit: String,
    val currentStock: Double,
    val lowStockThreshold: Double,
    val supplier: String = "",
) {
    val isLowStock: Boolean get() = currentStock <= lowStockThreshold
}

data class ExpenseEntry(
    val id: String,
    val category: String,
    val description: String,
    val amountPaise: Long,
    val recordedAtMs: Long,
) {
    val amountInr: Double get() = amountPaise / 100.0
}

@Keep
@IgnoreExtraProperties
data class VerificationAudit(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val submittedBy: String = "",
    val paymentState: String = PaymentState.UNVERIFIED.name,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class PaymentVerificationReport(
    val evidenceId: String = "",
    val extractedAmountInr: Int,
    val extractedUtr: String,
    val extractedRecipient: String,
    val extractedTime: String,
    val extractedStatus: String,
    val receiptScore: Int,
    val imageFormat: String,
    val imageDimensions: String,
    val imageRiskLevel: String,
    val imageMetaSummary: String,
    val metadataStatus: String = "UNAVAILABLE",
    val imageSha256: String,
    val perceptualHash: String = "",
    val duplicateUtrFound: Boolean,
    val duplicateHashFound: Boolean,
    val similarImageDetected: Boolean = false,
    val reconciledExactAmount: Boolean,
    val reconciledRecipient: Boolean,
    val reconciledUtrFormat: Boolean,
    val expectedAmountPaise: Long = 0L,
    val extractedAmountPaise: Long? = null,
    val evidenceConsistencyScore: Int = 0,
    val scoreBreakdown: EvidenceScoreBreakdown? = null,
    val decision: PaymentDecision = PaymentDecision.AWAITING_RECONCILIATION,
    val evidenceState: EvidenceState = EvidenceState.ANALYSIS_COMPLETED,
    val reasonCodes: List<String> = emptyList(),
    val overallState: PaymentState,
    val notes: String,
    val aiUsed: Boolean,
    val analysisVersion: String = "1.0",
) {
    val duplicateDetected: Boolean get() = duplicateUtrFound || duplicateHashFound || similarImageDetected
    val fullyReconciled: Boolean get() =
        reconciledExactAmount && reconciledRecipient && reconciledUtrFormat && !duplicateDetected

    fun toStructuredJson(orderId: String): String = JSONObject().apply {
        put("evidence_id", evidenceId.ifBlank { JSONObject.NULL })
        put("order_id", orderId)
        put("analysis_status", if (aiUsed || imageSha256.isNotBlank()) "completed" else "partial")
        put("expected_amount_paise", expectedAmountPaise)
        put("extracted_amount_paise", extractedAmountPaise ?: JSONObject.NULL)
        put("currency", "INR")
        put("recipient_match", if (!aiUsed) "unknown" else if (reconciledRecipient) "match" else "mismatch")
        put("transaction_reference", if (extractedUtr.isBlank()) JSONObject.NULL else extractedUtr.takeLast(4).padStart(extractedUtr.length, '*'))
        put("transaction_reference_status", if (duplicateUtrFound) "previously_claimed" else if (extractedUtr.isBlank()) "missing" else "unclaimed")
        put("transaction_timestamp_status", if (extractedTime.isBlank() || extractedTime == "Not detected") "unknown" else "consistent")
        put("visible_payment_status", extractedStatus.lowercase().ifBlank { "unknown" })
        put("metadata_status", metadataStatus.lowercase())
        put("exact_duplicate", duplicateHashFound)
        put("similar_image_detected", similarImageDetected)
        put("visual_anomaly_status", if (imageRiskLevel == "HIGH") "flagged" else if (imageRiskLevel == "MEDIUM") "review" else "none_detected")
        put("evidence_consistency_score", evidenceConsistencyScore)
        put("independent_payment_confirmation", false)
        put("decision", decision.name.lowercase())
        put("reason_codes", JSONArray(reasonCodes))
        put("analysis_version", analysisVersion)
    }.toString(2)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object CampusDepartments {
    val ALL = listOf(
        "Computer Engineering",
        "BCA / CS",
        "Mechanical / Civil",
        "Pharmacy",
        "Management",
        "Science",
        "Commerce & Law",
    )
    val SEMESTERS = listOf("1", "2", "3", "4", "5", "6", "7", "8")
}
