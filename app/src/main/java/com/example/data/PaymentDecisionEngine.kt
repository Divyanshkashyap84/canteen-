package com.example.data

/**
 * Deterministic Payment Decision & Authoritative Price Validation Engine.
 *
 * Strictly separated from AI visual analysis (Sections 15 & 16):
 * - Uses integer paise for all monetary calculations (never trusts client-supplied prices).
 * - Computes configurable 7-layer Evidence Consistency Score (total 100 weights):
 *   Amount (25) + Recipient (20) + Unique Ref (20) + Timestamp (15) + No Reuse (10)
 *   + Layout (5) + No Visual Anomalies (5).
 * - Score is NOT a probability of genuine payment.
 * - Missing metadata NEVER causes rejection.
 * - Even a score of 100 ALWAYS requires independent Layer-7 confirmation before VERIFIED_PAYMENT.
 */
object PaymentDecisionEngine {

    const val ANALYSIS_VERSION = "1.0"
    const val CHEESE_ADDON_PAISE = 2000L
    const val CHUTNEY_ADDON_PAISE = 1000L

    data class DecisionResult(
        val breakdown: EvidenceScoreBreakdown,
        val decision: PaymentDecision,
        val paymentState: PaymentState,
        val evidenceState: EvidenceState,
        val reasonCodes: List<String>,
        val summaryNote: String,
    )

    data class PriceValidationResult(
        val authoritativeTotalPaise: Long,
        val authoritativeTotalInr: Int,
        val mismatches: List<String>,
    ) {
        val isValid: Boolean get() = mismatches.isEmpty()
    }

    /**
     * Recalculate cart pricing purely from the canonical menu catalog in integer paise.
     * Prevents any manipulated client unit prices, variant deltas, or negative quantities.
     */
    fun validateAndCalculateCartPaise(
        cart: List<CartEntry>,
        canonicalCatalog: List<MenuItem>,
        claimedTotalPaise: Long? = null,
    ): PriceValidationResult {
        if (cart.isEmpty()) {
            return PriceValidationResult(0L, 0, listOf("CART_EMPTY"))
        }
        val byId = canonicalCatalog.associateBy { it.id }
        val mismatches = mutableListOf<String>()
        var totalPaise = 0L

        cart.forEach { entry ->
            val canonical = byId[entry.item.id]
            if (canonical == null) {
                mismatches.add("ITEM_NOT_FOUND:${entry.item.id}")
                return@forEach
            }
            if (!canonical.available) {
                mismatches.add("ITEM_UNAVAILABLE:${canonical.name}")
                return@forEach
            }
            if (entry.quantity !in 1..20) {
                mismatches.add("INVALID_QUANTITY:${canonical.name}")
                return@forEach
            }
            val parsedVariants = canonical.parsedVariants()
            val variantDeltaPaise = if (parsedVariants.isNotEmpty()) {
                val match = parsedVariants.firstOrNull { it.label.equals(entry.variantLabel, ignoreCase = true) }
                if (match == null) {
                    mismatches.add("INVALID_VARIANT:${canonical.name}:${entry.variantLabel}")
                    0L
                } else {
                    match.priceDeltaInr.toLong() * 100L
                }
            } else {
                0L
            }
            val unitPaise = (canonical.priceInr * 100L) +
                variantDeltaPaise +
                (if (entry.addCheese) CHEESE_ADDON_PAISE else 0L) +
                (if (entry.extraChutney) CHUTNEY_ADDON_PAISE else 0L)

            if (unitPaise <= 0L) {
                mismatches.add("INVALID_PRICE:${canonical.name}")
            } else {
                totalPaise += unitPaise * entry.quantity.toLong()
            }
        }

        if (claimedTotalPaise != null && claimedTotalPaise != totalPaise) {
            mismatches.add("PRICE_MISMATCH:claimed=$claimedTotalPaise,server=$totalPaise")
        }

        return PriceValidationResult(
            authoritativeTotalPaise = totalPaise,
            authoritativeTotalInr = (totalPaise / 100L).toInt(),
            mismatches = mismatches,
        )
    }

    /**
     * Evaluate structured 7-layer findings into deterministic decision + reason codes.
     */
    fun evaluate(
        expectedAmountPaise: Long,
        extractedAmountPaise: Long?,
        aiUsed: Boolean,
        recipientMatched: Boolean,
        resolvedReference: String,
        referenceFormatValid: Boolean,
        timestampConsistent: Boolean?,
        duplicateUtrFound: Boolean,
        exactDuplicateImageFound: Boolean,
        similarImageDetected: Boolean,
        metadataStatus: String,
        imageRiskLevel: String,
        visibleStatusLooksSuccess: Boolean,
        manualAndOcrRefMismatch: Boolean,
        independentPaymentConfirmed: Boolean = false,
        slotExpiredAtConfirmation: Boolean = false,
    ): DecisionResult {
        val reasonCodes = mutableListOf<String>()

        val amountPoints = when {
            extractedAmountPaise == null || extractedAmountPaise <= 0L -> {
                if (aiUsed) reasonCodes.add("AMOUNT_UNREADABLE")
                0
            }
            extractedAmountPaise == expectedAmountPaise -> 25
            else -> {
                reasonCodes.add("AMOUNT_MISMATCH")
                0
            }
        }

        val recipientPoints = when {
            !aiUsed -> 0
            recipientMatched -> 20
            else -> {
                reasonCodes.add("RECIPIENT_MISMATCH")
                0
            }
        }

        val uniqueRefPoints = when {
            resolvedReference.isBlank() -> {
                reasonCodes.add("MISSING_REFERENCE")
                0
            }
            duplicateUtrFound -> {
                reasonCodes.add("DUPLICATE_UTR_CLAIM")
                0
            }
            !referenceFormatValid -> {
                reasonCodes.add("INVALID_REFERENCE_FORMAT")
                8
            }
            else -> 20
        }

        val timestampPoints = when (timestampConsistent) {
            true -> 15
            false -> {
                reasonCodes.add("TIMESTAMP_INCONSISTENT")
                0
            }
            null -> 8 // unknown timestamp treated neutrally, not accused as mismatch
        }

        val noReusePoints = when {
            exactDuplicateImageFound -> {
                reasonCodes.add("EXACT_DUPLICATE_IMAGE")
                0
            }
            similarImageDetected -> {
                reasonCodes.add("SIMILAR_IMAGE_DETECTED")
                4
            }
            else -> 10
        }

        val layoutPoints = when (imageRiskLevel) {
            "LOW" -> 5
            "MEDIUM" -> 3
            else -> {
                reasonCodes.add("LAYOUT_OR_STRUCTURE_REVIEW")
                0
            }
        }

        val noVisualAnomalyPoints = when (imageRiskLevel) {
            "LOW" -> 5
            "MEDIUM" -> 3
            else -> {
                reasonCodes.add("VISUAL_ANOMALY")
                0
            }
        }

        // Missing metadata is explicitly tracked neutrally and NEVER triggers rejection
        if (metadataStatus.equals("UNAVAILABLE", ignoreCase = true)) {
            reasonCodes.add("METADATA_UNAVAILABLE")
        }
        if (manualAndOcrRefMismatch) {
            reasonCodes.add("REFERENCE_MISMATCH")
        }
        if (aiUsed && !visibleStatusLooksSuccess) {
            reasonCodes.add("VISIBLE_STATUS_NOT_SUCCESS")
        }

        val breakdown = EvidenceScoreBreakdown(
            amountPoints = amountPoints,
            recipientPoints = recipientPoints,
            uniqueRefPoints = uniqueRefPoints,
            timestampPoints = timestampPoints,
            noReusePoints = noReusePoints,
            layoutPoints = layoutPoints,
            noVisualAnomalyPoints = noVisualAnomalyPoints,
        )

        // Deterministic decision tree (independent of score alone!)
        val decision: PaymentDecision
        val paymentState: PaymentState
        val evidenceState: EvidenceState

        when {
            independentPaymentConfirmed && slotExpiredAtConfirmation -> {
                reasonCodes.add("LATE_PAYMENT_AFTER_EXPIRY")
                decision = PaymentDecision.RESCHEDULE_OR_REFUND_REVIEW
                paymentState = PaymentState.CONFIRMED
                evidenceState = EvidenceState.MANUAL_REVIEW_REQUIRED
            }
            independentPaymentConfirmed -> {
                decision = PaymentDecision.VERIFIED_PAYMENT
                paymentState = PaymentState.CONFIRMED
                evidenceState = EvidenceState.ANALYSIS_COMPLETED
            }
            duplicateUtrFound || exactDuplicateImageFound || similarImageDetected -> {
                decision = PaymentDecision.DUPLICATE_CLAIM_REVIEW
                paymentState = PaymentState.SUSPICIOUS
                evidenceState = EvidenceState.MANUAL_REVIEW_REQUIRED
            }
            "AMOUNT_MISMATCH" in reasonCodes ||
                "RECIPIENT_MISMATCH" in reasonCodes ||
                "REFERENCE_MISMATCH" in reasonCodes ||
                "VISUAL_ANOMALY" in reasonCodes ||
                "VISIBLE_STATUS_NOT_SUCCESS" in reasonCodes -> {
                decision = PaymentDecision.HOLD_FOR_REVIEW
                paymentState = PaymentState.SUSPICIOUS
                evidenceState = EvidenceState.MANUAL_REVIEW_REQUIRED
            }
            resolvedReference.isBlank() -> {
                decision = PaymentDecision.CLARIFICATION_REQUIRED
                paymentState = PaymentState.UNVERIFIED
                evidenceState = EvidenceState.MANUAL_REVIEW_REQUIRED
            }
            else -> {
                // Even a score of 100 MUST wait for independent merchant confirmation!
                decision = PaymentDecision.AWAITING_RECONCILIATION
                paymentState = PaymentState.UNVERIFIED
                evidenceState = EvidenceState.ANALYSIS_COMPLETED
            }
        }

        val summaryNote = buildString {
            when (decision) {
                PaymentDecision.VERIFIED_PAYMENT -> append("Confirmed via independent payment verification.")
                PaymentDecision.RESCHEDULE_OR_REFUND_REVIEW -> append("Confirmed payment arrived after slot expiry; reschedule or refund review required.")
                PaymentDecision.DUPLICATE_CLAIM_REVIEW -> append("Previous transaction claim or similar receipt detected; hold for authorized review.")
                PaymentDecision.HOLD_FOR_REVIEW -> append("Evidence mismatch or visual inconsistency flagged; awaiting manual review.")
                PaymentDecision.CLARIFICATION_REQUIRED -> append("Transaction reference missing; request clarification or reconcile manually.")
                PaymentDecision.AWAITING_RECONCILIATION -> append("Evidence consistency ${breakdown.totalScore}/100 (not proof of payment). Awaiting independent merchant confirmation.")
            }
        }

        return DecisionResult(
            breakdown = breakdown,
            decision = decision,
            paymentState = paymentState,
            evidenceState = evidenceState,
            reasonCodes = reasonCodes.distinct(),
            summaryNote = summaryNote,
        )
    }

    /**
     * Hamming distance between two 16-character hexadecimal 64-bit perceptual hashes.
     */
    fun perceptualHammingDistance(hashA: String, hashB: String): Int {
        if (hashA.length != 16 || hashB.length != 16) return Int.MAX_VALUE
        val a = hashA.toULongOrNull(16) ?: return Int.MAX_VALUE
        val b = hashB.toULongOrNull(16) ?: return Int.MAX_VALUE
        return java.lang.Long.bitCount((a xor b).toLong())
    }
}
