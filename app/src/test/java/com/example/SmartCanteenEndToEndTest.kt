package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BreakSlot
import com.example.data.CanteenOrder
import com.example.data.CartEntry
import com.example.data.CustomerIdentity
import com.example.data.CustomerType
import com.example.data.LocalCanteenStore
import com.example.data.MenuItem
import com.example.data.MerchantSettings
import com.example.data.OrderStatus
import com.example.data.PaymentApp
import com.example.data.PaymentDecision
import com.example.data.PaymentDecisionEngine
import com.example.data.PaymentState
import com.example.data.PaymentVerificationReport
import com.example.data.SlotStatus
import com.example.data.WorkloadEngine
import com.example.data.WorkloadState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartCanteenEndToEndTest {

    private lateinit var context: Context
    private lateinit var store: LocalCanteenStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smart_canteen_store_v2", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = LocalCanteenStore(context)
    }

    private fun validStudent() = CustomerIdentity(
        customerType = CustomerType.STUDENT,
        fullName = "Aarav Patel",
        mobileNumber = "9876543210",
        email = "aarav@swaminarayan.edu",
        enrollmentNo = "SU2026CS01",
        studentIdNo = "ID-1042",
        course = "Computer Engineering",
        semester = "5",
    )

    private fun sampleReport(
        expectedInr: Int,
        utr: String = "412345678901",
        sha256: String = "abc123sha256hashvalue",
        pHash: String = "0f0f0f0f0f0f0f0f",
        duplicateUtr: Boolean = false,
        duplicateHash: Boolean = false,
        similarImage: Boolean = false,
        metadataStatus: String = "UNAVAILABLE",
        score: Int = 100,
    ): PaymentVerificationReport {
        val decision = when {
            duplicateUtr || duplicateHash || similarImage -> PaymentDecision.DUPLICATE_CLAIM_REVIEW
            else -> PaymentDecision.AWAITING_RECONCILIATION
        }
        val state = if (decision == PaymentDecision.DUPLICATE_CLAIM_REVIEW) {
            PaymentState.SUSPICIOUS
        } else {
            PaymentState.UNVERIFIED
        }
        return PaymentVerificationReport(
            evidenceId = "ev_test_001",
            extractedAmountInr = expectedInr,
            extractedUtr = utr,
            extractedRecipient = "Smart Canteen",
            extractedTime = "11:28 AM",
            extractedStatus = "SUCCESS",
            receiptScore = 95,
            imageFormat = "PNG",
            imageDimensions = "1080×2400",
            imageRiskLevel = "LOW",
            imageMetaSummary = "PNG · 1080×2400 · Meta: $metadataStatus",
            metadataStatus = metadataStatus,
            imageSha256 = sha256,
            perceptualHash = pHash,
            duplicateUtrFound = duplicateUtr,
            duplicateHashFound = duplicateHash,
            similarImageDetected = similarImage,
            reconciledExactAmount = true,
            reconciledRecipient = true,
            reconciledUtrFormat = true,
            expectedAmountPaise = expectedInr.toLong() * 100L,
            extractedAmountPaise = expectedInr.toLong() * 100L,
            evidenceConsistencyScore = score,
            decision = decision,
            overallState = state,
            reasonCodes = if (metadataStatus == "UNAVAILABLE") listOf("METADATA_UNAVAILABLE") else emptyList(),
            notes = "Test evidence report",
            aiUsed = true,
        )
    }

    @Test
    fun authoritativePaisePricing_rejectsTamperedTotalsAndBadItems() {
        val dish = store.menuItems.value.first { it.available }
        val firstVariant = dish.parsedVariants().firstOrNull()?.label ?: "Regular"
        val firstDelta = dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0
        val validEntry = CartEntry(
            key = "k1",
            item = dish,
            variantLabel = firstVariant,
            variantDeltaInr = firstDelta,
            addCheese = true,
            quantity = 2,
        )
        val expectedPaise = ((dish.priceInr.toInt() + firstDelta + 20) * 2).toLong() * 100L

        val ok = PaymentDecisionEngine.validateAndCalculateCartPaise(
            cart = listOf(validEntry),
            canonicalCatalog = store.menuItems.value,
            claimedTotalPaise = expectedPaise,
        )
        assertTrue(ok.isValid)
        assertEquals(expectedPaise, ok.authoritativeTotalPaise)

        // Manipulated total rejected
        val tampered = PaymentDecisionEngine.validateAndCalculateCartPaise(
            cart = listOf(validEntry),
            canonicalCatalog = store.menuItems.value,
            claimedTotalPaise = 100L,
        )
        assertFalse(tampered.isValid)
        assertTrue(tampered.mismatches.any { it.startsWith("PRICE_MISMATCH") })

        // Unavailable item rejected
        val unavailableCatalog = store.menuItems.value.map {
            if (it.id == dish.id) it.copy(available = false) else it
        }
        val unavailResult = PaymentDecisionEngine.validateAndCalculateCartPaise(
            cart = listOf(validEntry),
            canonicalCatalog = unavailableCatalog,
        )
        assertFalse(unavailResult.isValid)
        assertTrue(unavailResult.mismatches.any { it.startsWith("ITEM_UNAVAILABLE") })

        // Invalid quantity rejected
        val badQty = validEntry.copy(quantity = 0)
        val badQtyResult = PaymentDecisionEngine.validateAndCalculateCartPaise(
            cart = listOf(badQty),
            canonicalCatalog = store.menuItems.value,
        )
        assertFalse(badQtyResult.isValid)
        assertTrue(badQtyResult.mismatches.any { it.startsWith("INVALID_QUANTITY") })

        // Invalid variant rejected when dish has defined variants
        val variantDish = store.menuItems.value.firstOrNull { it.parsedVariants().isNotEmpty() }
        if (variantDish != null) {
            val badVariant = CartEntry(
                key = "k2",
                item = variantDish,
                variantLabel = "NonExistentGoldVariant",
                variantDeltaInr = 0,
                quantity = 1,
            )
            val badVarResult = PaymentDecisionEngine.validateAndCalculateCartPaise(
                cart = listOf(badVariant),
                canonicalCatalog = store.menuItems.value,
            )
            assertFalse(badVarResult.isValid)
            assertTrue(badVarResult.mismatches.any { it.startsWith("INVALID_VARIANT") })
        }
    }

    @Test
    fun score100WithoutLayer7_alwaysAwaitsReconciliation() {
        val result = PaymentDecisionEngine.evaluate(
            expectedAmountPaise = 10_000L,
            extractedAmountPaise = 10_000L,
            aiUsed = true,
            recipientMatched = true,
            resolvedReference = "412345678901",
            referenceFormatValid = true,
            timestampConsistent = true,
            duplicateUtrFound = false,
            exactDuplicateImageFound = false,
            similarImageDetected = false,
            metadataStatus = "AVAILABLE",
            imageRiskLevel = "LOW",
            visibleStatusLooksSuccess = true,
            manualAndOcrRefMismatch = false,
            independentPaymentConfirmed = false,
        )
        assertEquals(100, result.breakdown.totalScore)
        assertEquals(PaymentDecision.AWAITING_RECONCILIATION, result.decision)
        assertEquals(PaymentState.UNVERIFIED, result.paymentState)
    }

    @Test
    fun missingMetadata_remainsNeutralAndNeverSuspicious() {
        val result = PaymentDecisionEngine.evaluate(
            expectedAmountPaise = 5_000L,
            extractedAmountPaise = 5_000L,
            aiUsed = true,
            recipientMatched = true,
            resolvedReference = "512345678902",
            referenceFormatValid = true,
            timestampConsistent = true,
            duplicateUtrFound = false,
            exactDuplicateImageFound = false,
            similarImageDetected = false,
            metadataStatus = "UNAVAILABLE",
            imageRiskLevel = "LOW",
            visibleStatusLooksSuccess = true,
            manualAndOcrRefMismatch = false,
            independentPaymentConfirmed = false,
        )
        assertEquals(100, result.breakdown.totalScore)
        assertEquals(PaymentState.UNVERIFIED, result.paymentState)
        assertEquals(PaymentDecision.AWAITING_RECONCILIATION, result.decision)
        assertTrue("METADATA_UNAVAILABLE" in result.reasonCodes)
    }

    @Test
    fun duplicateUtrExactHashAndSimilarDHash_triggerDuplicateClaimReview() {
        // Hamming distance check
        assertEquals(0, PaymentDecisionEngine.perceptualHammingDistance("0f0f0f0f0f0f0f0f", "0f0f0f0f0f0f0f0f"))
        assertEquals(1, PaymentDecisionEngine.perceptualHammingDistance("0f0f0f0f0f0f0f0f", "0f0f0f0f0f0f0f0e"))

        val utrDup = PaymentDecisionEngine.evaluate(
            expectedAmountPaise = 5000L,
            extractedAmountPaise = 5000L,
            aiUsed = true,
            recipientMatched = true,
            resolvedReference = "412345678901",
            referenceFormatValid = true,
            timestampConsistent = true,
            duplicateUtrFound = true,
            exactDuplicateImageFound = false,
            similarImageDetected = false,
            metadataStatus = "UNAVAILABLE",
            imageRiskLevel = "LOW",
            visibleStatusLooksSuccess = true,
            manualAndOcrRefMismatch = false,
        )
        assertEquals(PaymentDecision.DUPLICATE_CLAIM_REVIEW, utrDup.decision)
        assertEquals(PaymentState.SUSPICIOUS, utrDup.paymentState)

        val hashDup = utrDup.copy()
        val exactImg = PaymentDecisionEngine.evaluate(
            expectedAmountPaise = 5000L,
            extractedAmountPaise = 5000L,
            aiUsed = true,
            recipientMatched = true,
            resolvedReference = "412345678999",
            referenceFormatValid = true,
            timestampConsistent = true,
            duplicateUtrFound = false,
            exactDuplicateImageFound = true,
            similarImageDetected = false,
            metadataStatus = "UNAVAILABLE",
            imageRiskLevel = "LOW",
            visibleStatusLooksSuccess = true,
            manualAndOcrRefMismatch = false,
        )
        assertEquals(PaymentDecision.DUPLICATE_CLAIM_REVIEW, exactImg.decision)
        assertEquals(PaymentState.SUSPICIOUS, exactImg.paymentState)

        val simImg = PaymentDecisionEngine.evaluate(
            expectedAmountPaise = 5000L,
            extractedAmountPaise = 5000L,
            aiUsed = true,
            recipientMatched = true,
            resolvedReference = "412345678988",
            referenceFormatValid = true,
            timestampConsistent = true,
            duplicateUtrFound = false,
            exactDuplicateImageFound = false,
            similarImageDetected = true,
            metadataStatus = "UNAVAILABLE",
            imageRiskLevel = "LOW",
            visibleStatusLooksSuccess = true,
            manualAndOcrRefMismatch = false,
        )
        assertEquals(PaymentDecision.DUPLICATE_CLAIM_REVIEW, simImg.decision)
        assertEquals(PaymentState.SUSPICIOUS, simImg.paymentState)
        assertNotNull(hashDup)
    }

    @Test
    fun unlimitedSlotPreOrders_accept150And500And1000SessionsAndOrdersWithoutCap() {
        val baseSlot = store.breakSlots.value.first()
        assertEquals("Unlimited (∞)", baseSlot.orderLimitLabel())
        assertTrue(baseSlot.bookable())

        val now = 1_000_000L
        // 1,000 checkout sessions in one single OPEN slot MUST all succeed (no capacity cap)
        val t0 = System.nanoTime()
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(10)
        val successes = AtomicInteger(0)
        val failures = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(10)
        try {
            repeat(10) { worker ->
                pool.submit {
                    startGate.await()
                    for (i in 0 until 100) {
                        val r = store.reserveSlotAtomic(
                            slotId = baseSlot.id,
                            sessionId = "sess_${worker}_$i",
                            nowMs = now,
                        )
                        if (r.isSuccess) successes.incrementAndGet() else failures.incrementAndGet()
                    }
                    doneGate.countDown()
                }
            }
            startGate.countDown()
            doneGate.await()
        } finally {
            pool.shutdown()
        }
        assertEquals("All 1,000 sessions in one OPEN slot must succeed", 1000, successes.get())
        assertEquals("Zero capacity rejections expected", 0, failures.get())

        // Checkout session expiry clears incomplete payment session holds without acting as a slot cap
        val released = store.releaseExpiredReservations(nowMs = now + (10L * 60_000L) + 1_000L)
        assertEquals(1000, released)

        // Submit 150 genuine prepaid orders into ONE single OPEN slot via LocalCanteenStore
        val dish = store.menuItems.value.first { it.available }
        val variantLabel = dish.parsedVariants().firstOrNull()?.label ?: "Regular"
        val variantDelta = dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0
        val entry = CartEntry("k1", dish, variantLabel, variantDelta, quantity = 2)
        for (i in 1..150) {
            val utr = "40000000%04d".format(i)
            val res = store.submitPrepaidOrder(
                identity = validStudent(),
                department = "Computer Engineering",
                slot = baseSlot,
                cart = listOf(entry),
                totalAmountInr = entry.lineTotalInr,
                utrReference = utr,
                report = sampleReport(entry.lineTotalInr, utr = utr, sha256 = "sha_$i", pHash = "%016x".format(i)),
                paymentApp = PaymentApp.GPAY,
                sessionId = "order_sess_$i",
                nowMs = now,
            )
            assertTrue("Expected order #$i to succeed without cap", res.isSuccess)
        }
        assertEquals(150, store.orders.value.count { it.slotId == baseSlot.id })

        // Verify WorkloadEngine aggregates 150, 500, and 1,000+ confirmed orders in a single slot accurately
        val tAggStart = System.nanoTime()
        listOf(150, 500, 1000).forEach { count ->
            val syntheticOrders = (1..count).map { idx ->
                CanteenOrder(
                    id = "ord_$idx",
                    tokenCode = "SC-${1000 + idx}",
                    slotId = baseSlot.id,
                    slotLabel = baseSlot.label,
                    itemsSummary = if (idx % 2 == 0) "2x Butter Vadapav" else "1x Butter Vadapav, 1x Masala Tea",
                    itemCount = 2L,
                    totalAmountInr = 70L,
                    paymentState = PaymentState.CONFIRMED.name,
                    orderStatus = OrderStatus.ACCEPTED.name,
                    merchantConfirmed = true,
                )
            }
            val summaries = WorkloadEngine.computeSlotDemandSummaries(
                slots = listOf(baseSlot),
                orders = syntheticOrders,
                batchPreparedCounts = emptyMap(),
                settings = MerchantSettings(prepThroughputPerHour = 0),
            )
            val s = summaries.first()
            assertEquals(count, s.totalOrders)
            assertEquals(count, s.confirmedOrders)
            assertEquals(count * 2, s.totalFoodItems)
            assertEquals(WorkloadState.ESTIMATE_UNAVAILABLE, s.workloadState)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        val aggMs = (System.nanoTime() - tAggStart) / 1_000_000L
        println("STRESS_METRICS: 1000_sessions+150_persisted_orders_ms=$elapsedMs agg_150_500_1000_ms=$aggMs")
    }

    @Test
    fun manualSlotClosure_blocksNewOrdersPreservesConfirmedAndReopensCleanly() {
        val slot = store.breakSlots.value.first()
        val dish = store.menuItems.value.first { it.available }
        val entry = CartEntry("k1", dish, dish.parsedVariants().firstOrNull()?.label ?: "Regular", dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0, quantity = 1)

        val firstOrder = store.submitPrepaidOrder(
            identity = validStudent(),
            department = "Computer Engineering",
            slot = slot,
            cart = listOf(entry),
            totalAmountInr = entry.lineTotalInr,
            utrReference = "411111110001",
            report = sampleReport(entry.lineTotalInr, utr = "411111110001"),
        ).getOrThrow()
        assertTrue(store.confirmMerchantPayment(firstOrder.id, "RRN-KEEP-01").isSuccess)

        listOf(SlotStatus.MANUALLY_PAUSED, SlotStatus.HOLIDAY, SlotStatus.CLOSED).forEach { blockedStatus ->
            store.setSlotStatus(slot.id, blockedStatus)
            val updatedSlot = store.breakSlots.value.first { it.id == slot.id }
            assertFalse(updatedSlot.bookable())
            assertTrue(store.reserveSlotAtomic(slot.id, sessionId = "blocked_${blockedStatus.name}").isFailure)
            assertTrue(
                store.submitPrepaidOrder(
                    identity = validStudent(),
                    department = "Computer Engineering",
                    slot = updatedSlot,
                    cart = listOf(entry),
                    totalAmountInr = entry.lineTotalInr,
                    utrReference = "411111110099",
                    report = sampleReport(entry.lineTotalInr, utr = "411111110099"),
                ).isFailure
            )
            // Existing confirmed order MUST remain preserved
            assertTrue(store.orders.value.any { it.id == firstOrder.id && it.merchantConfirmed })
        }

        // Reopen slot -> accepts orders again
        store.setSlotStatus(slot.id, SlotStatus.OPEN)
        val reopened = store.breakSlots.value.first { it.id == slot.id }
        assertTrue(reopened.bookable())
        assertTrue(store.reserveSlotAtomic(slot.id, sessionId = "reopened_sess").isSuccess)
    }

    @Test
    fun batchPreparationAggregation_excludesUnverifiedAndTracksPartialCompletion() {
        val slot = store.breakSlots.value.first()
        val orders = listOf(
            CanteenOrder(
                id = "c1",
                slotId = slot.id,
                slotLabel = slot.label,
                itemsSummary = "100x Butter Vadapav",
                itemCount = 100L,
                paymentState = PaymentState.CONFIRMED.name,
                orderStatus = OrderStatus.ACCEPTED.name,
                merchantConfirmed = true,
            ),
            CanteenOrder(
                id = "c2",
                slotId = slot.id,
                slotLabel = slot.label,
                itemsSummary = "50x Butter Vadapav, 20x Masala Tea",
                itemCount = 70L,
                paymentState = PaymentState.CONFIRMED.name,
                orderStatus = OrderStatus.PREPARING.name,
                merchantConfirmed = true,
            ),
            // Unverified order MUST be excluded from kitchen batch totals
            CanteenOrder(
                id = "u1",
                slotId = slot.id,
                slotLabel = slot.label,
                itemsSummary = "99x Butter Vadapav",
                itemCount = 99L,
                paymentState = PaymentState.UNVERIFIED.name,
                orderStatus = OrderStatus.SUBMITTED.name,
                merchantConfirmed = false,
            ),
        )

        val batches = WorkloadEngine.aggregateBatchRequirements(orders, emptyMap(), onlyConfirmed = true)
        val vadapav = batches.first { it.dishLabel == "Butter Vadapav" }
        assertEquals(150, vadapav.totalQuantity)
        assertEquals(2, vadapav.orderCount)
        assertEquals(150, vadapav.remainingQuantity)

        // Record partial batch completion (50 prepared -> 100 remaining)
        val partial = store.recordBatchPrepared(vadapav.batchKey, addQty = 50, maxRequiredQty = vadapav.totalQuantity)
        assertEquals(50, partial.getOrThrow())
        val afterPartial = WorkloadEngine.aggregateBatchRequirements(orders, store.batchPreparedCounts.value)
            .first { it.dishLabel == "Butter Vadapav" }
        assertEquals(50, afterPartial.preparedQuantity)
        assertEquals(100, afterPartial.remainingQuantity)

        // Exceeding totalQuantity MUST clamp to maxRequiredQty (150)
        val over = store.recordBatchPrepared(vadapav.batchKey, addQty = 500, maxRequiredQty = vadapav.totalQuantity)
        assertEquals(150, over.getOrThrow())
    }

    @Test
    fun workloadAdvisoryEngine_reportsUnavailableWhenUnconfiguredAndAdvisesWhenConfigured() {
        val (unavail, _) = WorkloadEngine.estimateWorkloadState(
            itemsRemaining = 120,
            ordersDelayed = 0,
            prepThroughputPerHour = 0,
            slotDurationMinutes = 15,
            configuredStations = 2,
        )
        assertEquals(WorkloadState.ESTIMATE_UNAVAILABLE, unavail)

        // Effective slot capacity = (200 * 15 / 60) * 2 = 100 items
        assertEquals(
            WorkloadState.NORMAL,
            WorkloadEngine.estimateWorkloadState(30, 0, 200, 15, 2).first,
        )
        assertEquals(
            WorkloadState.INCREASED,
            WorkloadEngine.estimateWorkloadState(60, 0, 200, 15, 2).first,
        )
        assertEquals(
            WorkloadState.HIGH,
            WorkloadEngine.estimateWorkloadState(85, 0, 200, 15, 2).first,
        )
        assertEquals(
            WorkloadState.DELAY_EXPECTED,
            WorkloadEngine.estimateWorkloadState(140, 0, 200, 15, 2).first,
        )
        assertEquals(
            WorkloadState.DELAYED,
            WorkloadEngine.estimateWorkloadState(10, 1, 200, 15, 2).first,
        )
    }

    @Test
    fun csvExport_escapesValuesMasksUtrAndOmitsCustomerContactByDefault() {
        val order = CanteenOrder(
            tokenCode = "SC-2048",
            customerType = "STUDENT",
            studentName = "Diya Shah",
            mobileNumber = "9876543210",
            department = "Computer Engineering",
            slotLabel = "10:30 AM",
            itemsSummary = "2x Sandwich, \"Extra\" Cheese",
            itemCount = 2L,
            totalAmountInr = 120L,
            paymentState = PaymentState.CONFIRMED.name,
            merchantConfirmed = true,
            orderStatus = OrderStatus.ACCEPTED.name,
            decisionCode = PaymentDecision.VERIFIED_PAYMENT.name,
            utrReference = "412345678901",
        )
        val csv = WorkloadEngine.exportOrdersCsv(listOf(order), includeCustomerContact = false)
        assertFalse(csv.contains("Diya Shah"))
        assertFalse(csv.contains("9876543210"))
        assertFalse(csv.contains("412345678901"))
        assertTrue(csv.contains("********8901"))
        assertTrue(csv.contains("\"2x Sandwich, \"\"Extra\"\" Cheese\""))
    }

    @Test
    fun inventoryAndExpenses_startEmptyPersistAndFlagLowStock() {
        assertTrue(store.inventory.value.isEmpty())
        assertTrue(store.expenses.value.isEmpty())

        store.saveInventoryItem(
            id = null,
            name = "Pav Bread",
            unit = "pcs",
            currentStock = 18.0,
            lowStockThreshold = 25.0,
            supplier = "Local Bakery",
        )
        assertEquals(1, store.inventory.value.size)
        assertTrue(store.inventory.value.first().isLowStock)

        store.addExpense(category = "Ingredients", description = "Morning butter batch", amountInr = 450.50)
        assertEquals(1, store.expenses.value.size)
        assertEquals(45050L, store.expenses.value.first().amountPaise)
    }

    @Test
    fun kitchenQueueGate_blocksUnverifiedOrdersUntilLayer7Confirmed() {
        val dish = store.menuItems.value.first { it.available }
        val entry = CartEntry("k1", dish, dish.parsedVariants().firstOrNull()?.label ?: "Regular", dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0, quantity = 1)
        val slot = store.breakSlots.value.first()
        val submit = store.submitPrepaidOrder(
            identity = validStudent(),
            department = "Computer Engineering",
            slot = slot,
            cart = listOf(entry),
            totalAmountInr = entry.lineTotalInr,
            utrReference = "412345678901",
            report = sampleReport(entry.lineTotalInr),
            paymentApp = PaymentApp.GPAY,
        )
        assertTrue(submit.isSuccess)
        val order = submit.getOrThrow()
        assertFalse(order.merchantConfirmed)
        assertFalse(order.isEligibleForKitchen())

        // Every kitchen/collection transition MUST fail before Layer-7 confirmation
        listOf(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.COLLECTED).forEach { target ->
            val blocked = store.updateOrderStatus(order.id, target)
            assertTrue("Expected $target to be blocked when unverified", blocked.isFailure)
        }

        // Confirm Layer 7 -> now allowed
        val confirmed = store.confirmMerchantPayment(order.id, "RRN-99887766", slotExpired = false)
        assertTrue(confirmed.isSuccess)
        assertTrue(store.updateOrderStatus(order.id, OrderStatus.ACCEPTED).isSuccess)
        assertTrue(store.orders.value.first { it.id == order.id }.isEligibleForKitchen())
    }

    @Test
    fun collectedPickupToken_cannotBeReused() {
        val dish = store.menuItems.value.first { it.available }
        val entry = CartEntry("k1", dish, dish.parsedVariants().firstOrNull()?.label ?: "Regular", dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0, quantity = 1)
        val order = store.submitPrepaidOrder(
            identity = validStudent(),
            department = "Computer Engineering",
            slot = store.breakSlots.value.first(),
            cart = listOf(entry),
            totalAmountInr = entry.lineTotalInr,
            utrReference = "412345678911",
            report = sampleReport(entry.lineTotalInr, utr = "412345678911"),
        ).getOrThrow()

        store.confirmMerchantPayment(order.id, "RRN-111")
        assertTrue(store.updateOrderStatus(order.id, OrderStatus.ACCEPTED).isSuccess)
        assertTrue(store.updateOrderStatus(order.id, OrderStatus.COLLECTED).isSuccess)

        val reuseAttempt = store.updateOrderStatus(order.id, OrderStatus.COLLECTED)
        assertTrue("Collected token reuse must fail", reuseAttempt.isFailure)
    }

    @Test
    fun customerIdentityValidation_enforcesStudentFieldsButAllowsMinimalFaculty() {
        val incompleteStudent = CustomerIdentity(customerType = CustomerType.STUDENT, fullName = "Riya")
        assertFalse(incompleteStudent.isValid())

        assertTrue(validStudent().isValid())

        val minimalFaculty = CustomerIdentity(customerType = CustomerType.FACULTY_STAFF, fullName = "Dr. Mehta")
        assertTrue(minimalFaculty.isValid())
    }

    @Test
    fun lateConfirmedPayment_routesToRescheduleRequired() {
        val dish = store.menuItems.value.first { it.available }
        val entry = CartEntry("k1", dish, dish.parsedVariants().firstOrNull()?.label ?: "Regular", dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0, quantity = 1)
        val order = store.submitPrepaidOrder(
            identity = validStudent(),
            department = "Computer Engineering",
            slot = store.breakSlots.value.first(),
            cart = listOf(entry),
            totalAmountInr = entry.lineTotalInr,
            utrReference = "412345678922",
            report = sampleReport(entry.lineTotalInr, utr = "412345678922"),
        ).getOrThrow()

        val lateConfirm = store.confirmMerchantPayment(order.id, "RRN-LATE-22", slotExpired = true).getOrThrow()
        assertTrue(lateConfirm.merchantConfirmed)
        assertTrue(lateConfirm.slotExpiredAtConfirmation)
        assertEquals(OrderStatus.RESCHEDULE_REQUIRED, lateConfirm.parsedOrderStatus())
        assertEquals(PaymentDecision.RESCHEDULE_OR_REFUND_REVIEW, lateConfirm.parsedDecision())
    }

    @Test
    fun adminAuth_locksOutAfterFiveFailuresAndSupportsPasswordChange() {
        assertTrue(store.isUsingDefaultDevPassword())
        repeat(5) {
            val bad = store.verifyAdminLogin("Admin", "wrongpass")
            assertTrue(bad.isFailure)
        }
        val lockedAttempt = store.verifyAdminLogin("Admin", "admin123")
        assertTrue("Account must stay locked after 5 failures", lockedAttempt.isFailure)

        // Reset lockout counter in prefs to verify password change flow
        context.getSharedPreferences("smart_canteen_store_v2", Context.MODE_PRIVATE)
            .edit()
            .putInt("admin_fail_count", 0)
            .putLong("admin_lockout_until_ms", 0L)
            .commit()

        val ok = store.verifyAdminLogin("Admin", "admin123")
        assertTrue(ok.isSuccess)
        assertTrue(store.changeAdminPassword("admin123", "CampusSafe#2026").isSuccess)
        assertFalse(store.isUsingDefaultDevPassword())
        assertTrue(store.verifyAdminLogin("Admin", "admin123").isFailure)
        assertTrue(store.verifyAdminLogin("Admin", "CampusSafe#2026").isSuccess)
    }

    @Test
    fun duplicateUtrFingerprint_persistsAndIsDetectedOnSecondOrder() {
        val dish = store.menuItems.value.first { it.available }
        val entry = CartEntry("k1", dish, dish.parsedVariants().firstOrNull()?.label ?: "Regular", dish.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0, quantity = 1)
        val utr = "498765432100"
        val hash = "deadbeefcafebabe"
        val pHash = "aaaaaaaaaaaaaaaa"

        val first = store.submitPrepaidOrder(
            identity = validStudent(),
            department = "Computer Engineering",
            slot = store.breakSlots.value.first(),
            cart = listOf(entry),
            totalAmountInr = entry.lineTotalInr,
            utrReference = utr,
            report = sampleReport(entry.lineTotalInr, utr = utr, sha256 = hash, pHash = pHash),
        )
        assertTrue(first.isSuccess)

        val (dupUtr, dupHash) = store.checkReceiptDuplicates(utr, hash)
        assertTrue(dupUtr)
        assertTrue(dupHash)
        assertTrue(store.checkSimilarPerceptualHash("aaaaaaaaaaaaaaab")) // Hamming distance = 1
    }

    @Test
    fun structuredJsonReport_keepsLayer7FalseAndMasksTransactionReference() {
        val report = sampleReport(expectedInr = 85, utr = "412345678901")
        val json = JSONObject(report.toStructuredJson("ord_123"))
        assertEquals("ord_123", json.getString("order_id"))
        assertFalse(json.getBoolean("independent_payment_confirmation"))
        assertEquals("********8901", json.getString("transaction_reference"))
        assertEquals("awaiting_reconciliation", json.getString("decision"))
    }
}
