package com.example.data

/**
 * Pure, deterministic Intelligent Kitchen Workload & Bulk Food Preparation Engine.
 *
 * - Aggregates identical dishes across independently verified orders ONLY (Layer-7 gate respected).
 * - Calculates advisory WorkloadState from measured/configured throughput — NEVER blocks orders.
 * - Explicitly reports ESTIMATE_UNAVAILABLE when throughput has not been configured.
 */
object WorkloadEngine {

    private val ITEM_REGEX = Regex("^(\\d+)x\\s+(.+)$")

    fun parseOrderItems(itemsSummary: String): List<Pair<Int, String>> {
        if (itemsSummary.isBlank()) return emptyList()
        return itemsSummary.split(",").mapNotNull { part ->
            val clean = part.trim()
            if (clean.isEmpty()) return@mapNotNull null
            val match = ITEM_REGEX.find(clean)
            if (match != null) {
                val qty = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val label = match.groupValues[2].trim()
                if (label.isNotEmpty()) qty to label else null
            } else {
                1 to clean
            }
        }
    }

    /**
     * Aggregates identical dishes (including variant/customization text) per pickup slot
     * across confirmed orders that are not rejected or already collected.
     */
    fun aggregateBatchRequirements(
        orders: List<CanteenOrder>,
        batchPreparedCounts: Map<String, Int>,
        onlyConfirmed: Boolean = true,
    ): List<BatchDishRequirement> {
        data class Acc(var qty: Int = 0, val orderIds: MutableSet<String> = mutableSetOf(), var slotLabel: String = "", var dishLabel: String = "", var slotId: String = "")
        val map = linkedMapOf<String, Acc>()

        orders.forEach { order ->
            val status = order.parsedOrderStatus()
            if (status == OrderStatus.REJECTED || status == OrderStatus.COLLECTED) return@forEach
            if (onlyConfirmed && (!order.merchantConfirmed || order.parsedPaymentState() != PaymentState.CONFIRMED)) {
                return@forEach
            }
            parseOrderItems(order.itemsSummary).forEach { (qty, dishLabel) ->
                val batchKey = "${order.slotId}::${dishLabel.lowercase()}"
                val acc = map.getOrPut(batchKey) {
                    Acc(slotLabel = order.slotLabel, dishLabel = dishLabel, slotId = order.slotId)
                }
                acc.qty += qty
                acc.orderIds.add(order.id)
            }
        }

        return map.entries.map { (key, acc) ->
            val prepared = (batchPreparedCounts[key] ?: 0).coerceIn(0, acc.qty)
            BatchDishRequirement(
                batchKey = key,
                slotId = acc.slotId,
                slotLabel = acc.slotLabel,
                dishLabel = acc.dishLabel,
                totalQuantity = acc.qty,
                preparedQuantity = prepared,
                orderCount = acc.orderIds.size,
            )
        }.sortedWith(compareBy<BatchDishRequirement> { it.slotLabel }.thenByDescending { it.remainingQuantity })
    }

    /**
     * Computes live demand metrics per pickup slot with advisory WorkloadState.
     * NEVER caps or rejects orders based on order count.
     */
    fun computeSlotDemandSummaries(
        slots: List<BreakSlot>,
        orders: List<CanteenOrder>,
        batchPreparedCounts: Map<String, Int>,
        settings: MerchantSettings,
    ): List<SlotDemandSummary> {
        val ordersBySlot = orders.groupBy { it.slotId }
        val batchesBySlot = aggregateBatchRequirements(orders, batchPreparedCounts, onlyConfirmed = true)
            .groupBy { it.slotId }

        return slots.sortedBy { it.sortOrder }.map { slot ->
            val slotOrders = ordersBySlot[slot.id].orEmpty()
            val validOrders = slotOrders.filter { it.parsedOrderStatus() != OrderStatus.REJECTED }
            val confirmed = validOrders.filter { it.merchantConfirmed && it.parsedPaymentState() == PaymentState.CONFIRMED }
            val pendingPayments = validOrders.count { !it.merchantConfirmed }
            val totalFoodItems = confirmed.sumOf { it.itemCount.toInt() }
            val slotBatches = batchesBySlot[slot.id].orEmpty()
            val itemsPrepared = slotBatches.sumOf { it.preparedQuantity }
            val itemsRemaining = (totalFoodItems - itemsPrepared).coerceAtLeast(0)
            val ordersPrepared = confirmed.count {
                it.parsedOrderStatus() in listOf(OrderStatus.READY, OrderStatus.COLLECTED)
            }
            val ordersReady = confirmed.count { it.parsedOrderStatus() == OrderStatus.READY }
            val ordersCollected = confirmed.count { it.parsedOrderStatus() == OrderStatus.COLLECTED }
            val ordersDelayed = confirmed.count { it.parsedOrderStatus() == OrderStatus.DELAYED }

            val (wState, wNote) = estimateWorkloadState(
                itemsRemaining = itemsRemaining,
                ordersDelayed = ordersDelayed,
                prepThroughputPerHour = settings.prepThroughputPerHour,
                slotDurationMinutes = settings.slotDurationMinutes.toInt().coerceAtLeast(5),
                configuredStations = settings.configuredStations,
            )

            SlotDemandSummary(
                slot = slot,
                totalOrders = validOrders.size,
                confirmedOrders = confirmed.size,
                pendingPaymentOrders = pendingPayments,
                totalFoodItems = totalFoodItems,
                itemsPrepared = itemsPrepared,
                itemsRemaining = itemsRemaining,
                ordersPrepared = ordersPrepared,
                ordersReady = ordersReady,
                ordersCollected = ordersCollected,
                ordersDelayed = ordersDelayed,
                workloadState = wState,
                workloadNote = wNote,
            )
        }
    }

    fun estimateWorkloadState(
        itemsRemaining: Int,
        ordersDelayed: Int,
        prepThroughputPerHour: Int,
        slotDurationMinutes: Int,
        configuredStations: Int,
    ): Pair<WorkloadState, String> {
        if (ordersDelayed > 0) {
            return WorkloadState.DELAYED to "$ordersDelayed confirmed order(s) marked delayed — advisory only, ordering remains open."
        }
        if (itemsRemaining == 0) {
            return WorkloadState.NORMAL to "No remaining confirmed items queued."
        }
        if (prepThroughputPerHour <= 0) {
            return WorkloadState.ESTIMATE_UNAVAILABLE to
                "Configure measured kitchen throughput (items/hour) in Settings to calculate workload warnings."
        }
        val effectiveCapacityForSlot = ((prepThroughputPerHour.toDouble() * slotDurationMinutes) / 60.0) *
            configuredStations.coerceAtLeast(1)
        val ratio = if (effectiveCapacityForSlot > 0.0) itemsRemaining / effectiveCapacityForSlot else 1.0
        return when {
            ratio > 1.0 -> WorkloadState.DELAY_EXPECTED to
                "Estimated demand ($itemsRemaining items) exceeds configured throughput (${effectiveCapacityForSlot.toInt()}). Orders still accepted — start batch prep early."
            ratio >= 0.8 -> WorkloadState.HIGH to
                "High workload (~${(ratio * 100).toInt()}% of configured slot throughput). Assign extra prep support."
            ratio >= 0.5 -> WorkloadState.INCREASED to
                "Increased workload (~${(ratio * 100).toInt()}% of configured slot throughput)."
            else -> WorkloadState.NORMAL to
                "Within configured prep throughput (~${(ratio * 100).toInt()}%)."
        }
    }

    /**
     * Generates an RFC-4180 escaped CSV export from genuine recorded orders.
     * Excludes sensitive student email/enrollment identifiers unless includeCustomerContact is true.
     */
    fun exportOrdersCsv(orders: List<CanteenOrder>, includeCustomerContact: Boolean = false): String {
        val header = buildList {
            add("Token")
            add("CustomerType")
            add("Department")
            add("Slot")
            add("Items")
            add("ItemCount")
            add("TotalINR")
            add("PaymentState")
            add("MerchantConfirmed")
            add("OrderStatus")
            add("Decision")
            add("UTR_Masked")
            if (includeCustomerContact) {
                add("CustomerName")
                add("Mobile")
            }
        }.joinToString(",")

        val sb = StringBuilder(header).append('\n')
        orders.forEach { o ->
            val maskedUtr = if (o.utrReference.length > 4) {
                o.utrReference.takeLast(4).padStart(o.utrReference.length, '*')
            } else {
                o.utrReference
            }
            val row = buildList {
                add(o.tokenCode)
                add(o.customerType)
                add(o.department)
                add(o.slotLabel)
                add(o.itemsSummary)
                add(o.itemCount.toString())
                add(o.totalAmountInr.toString())
                add(o.paymentState)
                add(o.merchantConfirmed.toString())
                add(o.orderStatus)
                add(o.decisionCode)
                add(maskedUtr)
                if (includeCustomerContact) {
                    add(o.studentName)
                    add(o.mobileNumber)
                }
            }.joinToString(",") { csvEscape(it) }
            sb.append(row).append('\n')
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
