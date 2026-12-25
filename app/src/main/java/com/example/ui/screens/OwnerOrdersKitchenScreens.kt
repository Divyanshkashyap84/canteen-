package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BreakSlot
import com.example.data.CanteenOrder
import com.example.data.MerchantSettings
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentState
import com.example.data.RefundState
import com.example.data.UiState
import com.example.ui.theme.StatusUnverifiedBg
import com.example.ui.components.CompactOrderLayersSummary
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.PaymentMethodBadge
import com.example.ui.components.PaymentStateBadge
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.SageAccent
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusPreparing
import com.example.ui.theme.StatusSuspicious
import com.example.ui.theme.StatusUnverified

import androidx.compose.material3.LinearProgressIndicator
import com.example.data.BatchDishRequirement
import com.example.data.CentralSyncState
import com.example.data.SlotDemandSummary
import com.example.data.SlotStatus
import com.example.data.SyncStatus
import com.example.data.WorkloadEngine
import com.example.data.WorkloadState
import com.example.ui.theme.StatusConfirmedBright
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusPreparingBg
import com.example.ui.theme.StatusPreparingBright
import com.example.ui.theme.StatusSuspiciousBg
import com.example.ui.theme.StatusSuspiciousBright
import com.example.ui.theme.StatusUnverifiedBright

@Composable
fun OwnerDashboardScreen(
    ordersState: UiState<List<CanteenOrder>>,
    slots: List<BreakSlot> = emptyList(),
    batchPreparedCounts: Map<String, Int> = emptyMap(),
    settings: MerchantSettings,
    syncState: CentralSyncState = CentralSyncState(),
    menuDishCount: Int = 0,
    onToggleCanteenOpen: (Boolean) -> Unit,
    onNavigateTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed
    val infoColor = if (isDark) StatusPreparingBright else StatusPreparing
    val warnColor = if (isDark) StatusUnverifiedBright else StatusUnverified
    val errColor = if (isDark) StatusSuspiciousBright else StatusSuspicious
    val primaryTextAccent = MaterialTheme.colorScheme.onSurface

    val allOrders = (ordersState as? UiState.Success)?.data.orEmpty()
    val validOrders = remember(allOrders) { allOrders.filter { it.parsedOrderStatus() != OrderStatus.REJECTED } }
    val confirmedOrders = remember(validOrders) { validOrders.filter { it.merchantConfirmed && it.parsedPaymentState() == PaymentState.CONFIRMED } }
    val confirmedRevenue = confirmedOrders.sumOf { it.totalAmountInr }
    val totalItemsRequired = confirmedOrders.sumOf { it.itemCount.toInt() }
    val pendingCount = validOrders.count { it.parsedOrderStatus() == OrderStatus.SUBMITTED }
    val readyCount = confirmedOrders.count { it.parsedOrderStatus() == OrderStatus.READY }
    val delayedCount = confirmedOrders.count { it.parsedOrderStatus() == OrderStatus.DELAYED }
    val flaggedCount = allOrders.count { it.parsedPaymentState() == PaymentState.SUSPICIOUS }
    val openSlotCount = slots.count { it.parsedStatus() == SlotStatus.OPEN }
    val slotSummaries = remember(slots, allOrders, batchPreparedCounts, settings) {
        WorkloadEngine.computeSlotDemandSummaries(slots, allOrders, batchPreparedCounts, settings)
    }

    // Interactive walkthrough state (explicitly labeled Simulation Preview)
    var simStatus by remember { mutableStateOf("WAITING") }
    var simRejectReason by remember { mutableStateOf("Item unavailable") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "owner_hero_card") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = ForestPrimary),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("OWNER WORKSPACE", style = MaterialTheme.typography.labelSmall, color = SageAccent)
                            Text("Today's Overview", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        }
                        Surface(
                            color = if (settings.canteenOpen) StatusConfirmed else StatusSuspicious,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = if (settings.canteenOpen) "Open" else "Paused",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (settings.canteenOpen) "Canteen accepting orders" else "New orders temporarily paused",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Switch(
                            checked = settings.canteenOpen,
                            onCheckedChange = onToggleCanteenOpen,
                            modifier = Modifier.testTag("owner_canteen_open_switch"),
                        )
                    }
                }
            }
        }

        item(key = "owner_sync_banner") {
            val (bgColor, fgColor) = when (syncState.status) {
                SyncStatus.SYNCED -> (if (isDark) Color(0xFF143528) else StatusConfirmedBg) to okColor
                SyncStatus.OFFLINE, SyncStatus.ERROR -> (if (isDark) Color(0xFF3E1818) else StatusSuspiciousBg) to errColor
                SyncStatus.CONNECTING -> (if (isDark) Color(0xFF172B4D) else StatusPreparingBg) to infoColor
                SyncStatus.STALE, SyncStatus.NOT_CONFIGURED -> (if (isDark) Color(0xFF3B2B0A) else StatusUnverifiedBg) to warnColor
            }
            val lastSyncText = remember(syncState.lastSyncedAtMs) {
                if (syncState.lastSyncedAtMs > 0L) {
                    val mins = ((System.currentTimeMillis() - syncState.lastSyncedAtMs) / 60_000L).coerceAtLeast(0L)
                    "Last synced ${mins}m ago"
                } else {
                    "Not yet synced to production API"
                }
            }
            Surface(
                color = bgColor,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, fgColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("owner_sync_status_banner"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = syncState.status.displayLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = fgColor,
                    )
                    Text(
                        text = "${syncState.detailMessage}\n$lastSyncText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                    )
                }
            }
        }

        item(key = "owner_kpi_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile("Orders Today", "${validOrders.size}", primaryTextAccent, Modifier.weight(1f))
                    KpiTile("Menu Dishes", "$menuDishCount (${menuDishCount + 7})", infoColor, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile("Verified Revenue", "₹$confirmedRevenue", okColor, Modifier.weight(1f))
                    KpiTile("Items Ordered", "$totalItemsRequired", primaryTextAccent, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile("Pending Review", "$pendingCount", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    KpiTile("Open Slots", "$openSlotCount / ${slots.size}", okColor, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile("Ready / Delayed", "$readyCount / $delayedCount", if (delayedCount > 0) errColor else infoColor, Modifier.weight(1f))
                    KpiTile("Flagged Payments", "$flaggedCount", if (flaggedCount > 0) errColor else okColor, Modifier.weight(1f))
                }
            }
        }

        if (slotSummaries.isNotEmpty()) {
            item(key = "pickup_schedule_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Today's Pickup Schedule (Staff Capacity: ${settings.configuredStations} stns)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Configure capacity thresholds & operating status inside More → Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(slotSummaries, key = { "dash_slot_${it.slot.id}" }) { summary ->
                SlotDemandCard(summary = summary, onOpenKitchen = { onNavigateTab(3) })
            }
        }

        item(key = "owner_quick_mgmt") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick Management", style = MaterialTheme.typography.titleLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile("Orders", Icons.Rounded.ReceiptLong, Modifier.weight(1f)) { onNavigateTab(1) }
                    QuickTile("POS Bill", Icons.Rounded.CurrencyRupee, Modifier.weight(1f)) { onNavigateTab(2) }
                    QuickTile("Kitchen", Icons.Rounded.Kitchen, Modifier.weight(1f)) { onNavigateTab(3) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile("Finance", Icons.Rounded.AccountBalance, Modifier.weight(1f)) { onNavigateTab(4) }
                    QuickTile("GST", Icons.Rounded.AccountBalanceWallet, Modifier.weight(1f)) { onNavigateTab(4) }
                    QuickTile("More ERP", Icons.Rounded.AdminPanelSettings, Modifier.weight(1f)) { onNavigateTab(4) }
                }
            }
        }

        // Interactive Order Simulation (clearly labeled as demo simulation)
        item(key = "interactive_simulation_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("INTERACTIVE ORDER SIMULATION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("Order #SC1024 · Demo Sync", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            color = SageAccent,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                "Simulation Preview",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        "Demo student · Computer Engineering · Pickup 11:30 AM\nPlain Maggi × 1 (₹50) · Regular Puff × 1 (₹25) · Tea × 1 (₹10)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total (Simulated Verified)", style = MaterialTheme.typography.titleSmall)
                        Text("₹85", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Surface(
                        color = when (simStatus) {
                            "ACCEPTED" -> SageAccent
                            "REJECTED" -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Student Website Sync Preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = when (simStatus) {
                                    "ACCEPTED" -> "Order accepted — Pickup confirmed for 11:30 AM."
                                    "REJECTED" -> "Order rejected — Reason: $simRejectReason. Refund options shown."
                                    else -> "Waiting for acceptance — The canteen is reviewing your order."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (simStatus == "WAITING") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { simStatus = "ACCEPTED" },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("sim_accept_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusConfirmed),
                            ) {
                                Text("Accept Order")
                            }
                            OutlinedButton(
                                onClick = { simStatus = "REJECTED" },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("sim_reject_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusSuspicious),
                            ) {
                                Text("Reject Order")
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { simStatus = "WAITING" },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sim_reset_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Demonstration")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotDemandCard(
    summary: SlotDemandSummary,
    onOpenKitchen: () -> Unit,
) {
    val slot = summary.slot
    val open = slot.parsedStatus() == SlotStatus.OPEN
    val workloadColor = when (summary.workloadState) {
        WorkloadState.NORMAL -> StatusConfirmed
        WorkloadState.INCREASED -> StatusPreparing
        WorkloadState.HIGH -> StatusUnverified
        WorkloadState.DELAY_EXPECTED, WorkloadState.DELAYED -> StatusSuspicious
        WorkloadState.ESTIMATE_UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenKitchen),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${slot.windowText} · ${slot.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(slot.department, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    color = if (open) StatusConfirmedBg else StatusSuspiciousBg,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = slot.parsedStatus().displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (open) StatusConfirmed else StatusSuspicious,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricMini("Orders", "${summary.totalOrders}")
                MetricMini("Items", "${summary.totalFoodItems}")
                MetricMini("Prepared", "${summary.ordersPrepared}/${summary.confirmedOrders}")
                MetricMini("Order Limit", "∞")
            }
            if (summary.totalOrders > 0) {
                val pct = if (summary.totalFoodItems > 0) (summary.itemsPrepared.toFloat() / summary.totalFoodItems).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = StatusConfirmed,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Workload: ${summary.workloadState.displayLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = workloadColor,
                    fontWeight = FontWeight.SemiBold,
                )
                if (summary.pendingPaymentOrders > 0) {
                    Text(
                        text = "${summary.pendingPaymentOrders} awaiting payment",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusUnverified,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
fun OwnerOrdersScreen(
    ordersState: UiState<List<CanteenOrder>>,
    availableSlots: List<BreakSlot> = emptyList(),
    onConfirmMerchantPayment: (orderId: String, merchantRef: String, slotExpired: Boolean) -> Unit,
    onRequestClarification: (orderId: String, note: String) -> Unit = { _, _ -> },
    onMarkSuperseded: (orderId: String, note: String) -> Unit = { _, _ -> },
    onRescheduleOrder: (orderId: String, newSlot: BreakSlot) -> Unit = { _, _ -> },
    onAcceptOrder: (orderId: String) -> Unit,
    onRejectOrder: (orderId: String, reason: String) -> Unit,
    onUpdateRefundState: (orderId: String, state: RefundState, ref: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var rejectingOrder by remember { mutableStateOf<CanteenOrder?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var confirmingOrder by remember { mutableStateOf<CanteenOrder?>(null) }
    var merchantRefInput by remember { mutableStateOf("") }
    var confirmSlotExpired by remember { mutableStateOf(false) }
    var clarificationOrder by remember { mutableStateOf<CanteenOrder?>(null) }
    var clarificationNote by remember { mutableStateOf("") }
    var reschedulingOrder by remember { mutableStateOf<CanteenOrder?>(null) }

    when (ordersState) {
        is UiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStatePanel(Icons.Rounded.ReceiptLong, "Could not load orders", ordersState.message)
        }
        is UiState.Success -> {
            val allOrders = ordersState.data
            val pendingCount = allOrders.count { it.parsedOrderStatus() == OrderStatus.SUBMITTED }
            val suspiciousCount = allOrders.count { it.parsedPaymentState() == PaymentState.SUSPICIOUS }
            val revenue = allOrders.filter { it.merchantConfirmed }.sumOf { it.totalAmountInr }

            val filtered = remember(allOrders, selectedFilter, searchQuery) {
                val byFilter = when (selectedFilter) {
                    "Pending" -> allOrders.filter { it.parsedOrderStatus() == OrderStatus.SUBMITTED }
                    "Suspicious" -> allOrders.filter { it.parsedPaymentState() == PaymentState.SUSPICIOUS }
                    "Confirmed" -> allOrders.filter { it.merchantConfirmed }
                    "Preparing" -> allOrders.filter { it.parsedOrderStatus() == OrderStatus.PREPARING }
                    "Partial" -> allOrders.filter { it.parsedOrderStatus() == OrderStatus.PARTIALLY_PREPARED }
                    "Delayed" -> allOrders.filter { it.parsedOrderStatus() == OrderStatus.DELAYED }
                    "Reschedule" -> allOrders.filter { it.parsedOrderStatus() == OrderStatus.RESCHEDULE_REQUIRED }
                    "Refunds" -> allOrders.filter { it.parsedRefundState() != RefundState.NONE }
                    else -> allOrders
                }
                val q = searchQuery.trim().lowercase()
                if (q.isEmpty()) byFilter else byFilter.filter {
                    it.tokenCode.lowercase().contains(q) ||
                        it.studentName.lowercase().contains(q) ||
                        it.itemsSummary.lowercase().contains(q) ||
                        it.utrReference.lowercase().contains(q) ||
                        it.slotLabel.lowercase().contains(q)
                }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "kpi_row") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiTile("Pending", "$pendingCount", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        KpiTile("Flagged", "$suspiciousCount", StatusSuspicious, Modifier.weight(1f))
                        KpiTile("Confirmed", "₹$revenue", StatusConfirmed, Modifier.weight(1f))
                    }
                }
                item(key = "search_orders") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search token, customer, dish, slot, or UTR...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("owner_orders_search"),
                    )
                }
                item(key = "filter_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("All", "Pending", "Confirmed", "Preparing", "Partial", "Delayed", "Suspicious", "Reschedule", "Refunds")) { chip ->
                            FilterChip(
                                selected = selectedFilter == chip,
                                onClick = { selectedFilter = chip },
                                label = { Text(chip) },
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        EmptyStatePanel(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No matching orders",
                            subtitle = "New student orders with 7-layer payment investigation reports appear here live.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { order ->
                        OwnerOrderCard(
                            order = order,
                            onConfirmPayment = {
                                merchantRefInput = order.utrReference
                                confirmSlotExpired = false
                                confirmingOrder = order
                            },
                            onRequestClarification = {
                                clarificationNote = ""
                                clarificationOrder = order
                            },
                            onMarkSuperseded = {
                                onMarkSuperseded(order.id, "Marked superseded during admin review.")
                            },
                            onReschedule = {
                                reschedulingOrder = order
                            },
                            onAccept = { onAcceptOrder(order.id) },
                            onReject = {
                                rejectReason = ""
                                rejectingOrder = order
                            },
                            onProcessRefund = { state ->
                                onUpdateRefundState(order.id, state, "RF-${order.tokenCode}")
                            },
                        )
                    }
                }
            }
        }
    }

    confirmingOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { confirmingOrder = null },
            title = { Text("Confirm Merchant Settlement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Only confirm after verifying ₹${order.totalAmountInr} actually settled in your authorized merchant account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = merchantRefInput,
                        onValueChange = { merchantRefInput = it },
                        label = { Text("Merchant Ref / Bank RRN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { confirmSlotExpired = !confirmSlotExpired },
                    ) {
                        Checkbox(
                            checked = confirmSlotExpired,
                            onCheckedChange = { confirmSlotExpired = it },
                        )
                        Text(
                            "Confirmed after slot expiry (requires reschedule/refund review)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmMerchantPayment(order.id, merchantRefInput, confirmSlotExpired)
                        confirmingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusConfirmed),
                ) { Text("Mark Confirmed") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingOrder = null }) { Text("Cancel") }
            },
        )
    }

    clarificationOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { clarificationOrder = null },
            title = { Text("Request Evidence Clarification · ${order.tokenCode}") },
            text = {
                OutlinedTextField(
                    value = clarificationNote,
                    onValueChange = { clarificationNote = it },
                    label = { Text("Note for customer") },
                    placeholder = { Text("e.g., Please upload a clearer screenshot with full UTR") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestClarification(order.id, clarificationNote)
                        clarificationOrder = null
                    }
                ) { Text("Send Request") }
            },
            dismissButton = {
                TextButton(onClick = { clarificationOrder = null }) { Text("Cancel") }
            },
        )
    }

    reschedulingOrder?.let { order ->
        val bookable = availableSlots.filter { it.bookable() }
        AlertDialog(
            onDismissRequest = { reschedulingOrder = null },
            title = { Text("Reschedule ${order.tokenCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pick an open break slot for this late-confirmed order:", style = MaterialTheme.typography.bodySmall)
                    if (bookable.isEmpty()) {
                        Text("No open slots available right now.", style = MaterialTheme.typography.bodySmall, color = StatusSuspicious)
                    } else {
                        bookable.take(6).forEach { slot ->
                            OutlinedButton(
                                onClick = {
                                    onRescheduleOrder(order.id, slot)
                                    reschedulingOrder = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("${slot.label} · ${slot.windowText} (${slot.orderLimitLabel()})")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { reschedulingOrder = null }) { Text("Close") }
            },
        )
    }

    rejectingOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { rejectingOrder = null },
            title = { Text("Reject ${order.tokenCode}") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Reason shown to student") },
                    placeholder = { Text("e.g., Payment not received / sold out") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectOrder(order.id, rejectReason)
                        rejectingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuspicious),
                ) { Text("Reject Order") }
            },
            dismissButton = {
                TextButton(onClick = { rejectingOrder = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun KpiTile(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
private fun OwnerOrderCard(
    order: CanteenOrder,
    onConfirmPayment: () -> Unit,
    onRequestClarification: () -> Unit,
    onMarkSuperseded: () -> Unit,
    onReschedule: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onProcessRefund: (RefundState) -> Unit,
) {
    val status = order.parsedOrderStatus()
    val refundState = order.parsedRefundState()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (order.parsedPaymentState() == PaymentState.SUSPICIOUS) StatusSuspicious.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${order.tokenCode} · ₹${order.totalAmountInr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${order.studentName} · ${order.parsedCustomerType().displayLabel} · ${order.department}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OrderStatusBadge(status)
            }
            val contactParts = buildList {
                if (order.mobileNumber.isNotBlank()) add(order.mobileNumber)
                if (order.emailAddress.isNotBlank()) add(order.emailAddress)
                if (order.enrollmentNo.isNotBlank()) add("Enroll: ${order.enrollmentNo}")
                if (order.studentIdNo.isNotBlank()) add("ID: ${order.studentIdNo}")
                if (order.semester.isNotBlank()) add("Sem ${order.semester}")
            }
            if (contactParts.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = contactParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
            Text("Pickup: ${order.slotLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PaymentMethodBadge(order.parsedPaymentMethod())
                PaymentStateBadge(order.parsedPaymentState())
            }
            // Payment Investigation metadata
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Payment Investigation (v${order.analysisVersion})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Evidence Consistency Score: ${order.evidenceConsistencyScore}/100 (not proof of payment)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Evidence state: ${order.parsedEvidenceState().name} · ${order.parsedPaymentApp().displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CompactOrderLayersSummary(order)
                }
            }

            if (!order.merchantConfirmed && status != OrderStatus.REJECTED) {
                OutlinedButton(
                    onClick = onConfirmPayment,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_merchant_${order.tokenCode}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp), tint = StatusConfirmed)
                    Spacer(Modifier.width(6.dp))
                    Text("Verify Merchant Settlement", color = StatusConfirmed)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRequestClarification,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("request_clarification_${order.tokenCode}"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Clarify")
                    }
                    OutlinedButton(
                        onClick = onMarkSuperseded,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mark_superseded_${order.tokenCode}"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Supersede")
                    }
                }
            }

            if (status == OrderStatus.RESCHEDULE_REQUIRED) {
                Button(
                    onClick = onReschedule,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reschedule_order_${order.tokenCode}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusUnverified),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reschedule Pickup Slot")
                }
            }

            if (status == OrderStatus.SUBMITTED) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAccept,
                        enabled = order.merchantConfirmed && order.parsedPaymentState() == PaymentState.CONFIRMED,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accept_order_${order.tokenCode}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusConfirmed),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (order.merchantConfirmed) "Accept" else "Confirm First")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reject_order_${order.tokenCode}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusSuspicious),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
            }

            if (refundState == RefundState.REQUESTED) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onProcessRefund(RefundState.MANUAL_PENDING) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Mark Manual Refund") }
                    OutlinedButton(
                        onClick = { onProcessRefund(RefundState.COMPLETED) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Refunded") }
                }
            } else if (refundState == RefundState.MANUAL_PENDING) {
                Button(
                    onClick = { onProcessRefund(RefundState.COMPLETED) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusConfirmed),
                ) { Text("Mark Refund Completed") }
            }
        }
    }
}

@Composable
fun OwnerKitchenScreen(
    ordersState: UiState<List<CanteenOrder>>,
    batchPreparedCounts: Map<String, Int> = emptyMap(),
    onRecordBatchPrepared: (batchKey: String, addQty: Int, maxRequiredQty: Int) -> Unit = { _, _, _ -> },
    onAdvanceOrder: (orderId: String, nextStatus: OrderStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewMode by remember { mutableStateOf("BATCH") } // "BATCH" | "ORDERS"

    when (ordersState) {
        is UiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStatePanel(Icons.Rounded.Kitchen, "Kitchen display error", ordersState.message)
        }
        is UiState.Success -> {
            // Strict Kitchen Queue Gate: unverified orders are NEVER sent to kitchen prep
            val active = remember(ordersState.data) {
                ordersState.data.filter { it.isEligibleForKitchen() }.sortedBy { it.slotLabel }
            }
            val batches = remember(ordersState.data, batchPreparedCounts) {
                WorkloadEngine.aggregateBatchRequirements(ordersState.data, batchPreparedCounts, onlyConfirmed = true)
            }
            val heldBackCount = remember(ordersState.data) {
                ordersState.data.count {
                    !it.merchantConfirmed &&
                        it.parsedOrderStatus() !in listOf(OrderStatus.REJECTED, OrderStatus.COLLECTED)
                }
            }

            Column(modifier = modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = viewMode == "BATCH",
                        onClick = { viewMode = "BATCH" },
                        label = { Text("Batch Prep (${batches.sumOf { it.remainingQuantity }} rem)") },
                        modifier = Modifier.testTag("kitchen_tab_batch"),
                    )
                    FilterChip(
                        selected = viewMode == "ORDERS",
                        onClick = { viewMode = "ORDERS" },
                        label = { Text("Orders (${active.size})") },
                        modifier = Modifier.testTag("kitchen_tab_orders"),
                    )
                }

                if (viewMode == "BATCH") {
                    if (batches.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Kitchen,
                                    title = "No confirmed dishes to batch",
                                    subtitle = "Identical dishes across independently confirmed (Layer-7) orders automatically aggregate here.",
                                )
                                if (heldBackCount > 0) {
                                    Surface(color = StatusUnverifiedBg, shape = RoundedCornerShape(14.dp)) {
                                        Text(
                                            "$heldBackCount unverified order${if (heldBackCount == 1) "" else "s"} held back pending Layer-7 payment confirmation.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusUnverified,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val groupedBatches = remember(batches) { batches.groupBy { it.slotLabel } }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (heldBackCount > 0) {
                                item(key = "batch_gate_banner") {
                                    Surface(color = StatusUnverifiedBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            "Kitchen Gate active: $heldBackCount unverified order${if (heldBackCount == 1) "" else "s"} excluded until Layer-7 confirmation.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusUnverified,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                            }
                            groupedBatches.forEach { (slotLabel, slotBatches) ->
                                item(key = "batch_hdr_$slotLabel") {
                                    Surface(
                                        color = ForestPrimary,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(slotLabel, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${slotBatches.sumOf { it.totalQuantity }} total · ${slotBatches.sumOf { it.remainingQuantity }} left",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SageAccent,
                                            )
                                        }
                                    }
                                }
                                items(slotBatches, key = { it.batchKey }) { batch ->
                                    BatchPrepCard(
                                        batch = batch,
                                        onAddPrepared = { qty -> onRecordBatchPrepared(batch.batchKey, qty, batch.totalQuantity) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (active.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Kitchen,
                                    title = "Kitchen queue is clear",
                                    subtitle = "Only independently confirmed (Layer-7) and accepted orders appear here.",
                                )
                                if (heldBackCount > 0) {
                                    Surface(color = StatusUnverifiedBg, shape = RoundedCornerShape(14.dp)) {
                                        Text(
                                            "$heldBackCount unverified order${if (heldBackCount == 1) "" else "s"} held back pending Layer-7 payment confirmation.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusUnverified,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val grouped = remember(active) { active.groupBy { it.slotLabel } }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (heldBackCount > 0) {
                                item(key = "kitchen_gate_banner") {
                                    Surface(color = StatusUnverifiedBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            "Kitchen Gate active: $heldBackCount unverified order${if (heldBackCount == 1) "" else "s"} held back pending Layer-7 payment confirmation.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusUnverified,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                            }
                            grouped.forEach { (slotLabel, slotOrders) ->
                                item(key = "slot_hdr_$slotLabel") {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondary,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(slotLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondary, fontWeight = FontWeight.Bold)
                                            Text("${slotOrders.size} tickets · ${slotOrders.sumOf { it.itemCount }} items", style = MaterialTheme.typography.bodySmall, color = SageAccent)
                                        }
                                    }
                                }
                                items(slotOrders, key = { "kds_${it.id}" }) { order ->
                                    val status = order.parsedOrderStatus()
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("${order.tokenCode} · ${order.department}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                                OrderStatusBadge(status)
                                            }
                                            Text(order.itemsSummary, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                            Text("Customer: ${order.studentName} · PIN ${order.pickupPin}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            val (label, next, color) = when (status) {
                                                OrderStatus.ACCEPTED -> Triple("Start Preparing", OrderStatus.PREPARING, StatusPreparing)
                                                OrderStatus.PREPARING -> Triple("Mark Partial Prep", OrderStatus.PARTIALLY_PREPARED, StatusUnverified)
                                                OrderStatus.PARTIALLY_PREPARED, OrderStatus.DELAYED -> Triple("Mark Ready for Pickup", OrderStatus.READY, StatusConfirmed)
                                                else -> Triple("Complete & Mark Collected", OrderStatus.COLLECTED, MaterialTheme.colorScheme.secondary)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onAdvanceOrder(order.id, next) },
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = color),
                                                ) {
                                                    Text(label, fontWeight = FontWeight.Bold)
                                                }
                                                if (status != OrderStatus.READY && status != OrderStatus.DELAYED) {
                                                    OutlinedButton(
                                                        onClick = { onAdvanceOrder(order.id, OrderStatus.DELAYED) },
                                                        modifier = Modifier.height(48.dp),
                                                        shape = RoundedCornerShape(12.dp),
                                                    ) { Text("Delay") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchPrepCard(
    batch: BatchDishRequirement,
    onAddPrepared: (Int) -> Unit,
) {
    val progress = if (batch.totalQuantity > 0) batch.preparedQuantity.toFloat() / batch.totalQuantity else 0f
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(batch.dishLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Across ${batch.orderCount} confirmed order(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "${batch.preparedQuantity}/${batch.totalQuantity}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (batch.remainingQuantity == 0) StatusConfirmed else ForestPrimary,
                )
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = StatusConfirmed,
            )
            if (batch.remainingQuantity > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 5, 10).filter { it <= batch.remainingQuantity }.forEach { step ->
                        OutlinedButton(
                            onClick = { onAddPrepared(step) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("+$step") }
                    }
                    Button(
                        onClick = { onAddPrepared(batch.remainingQuantity) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusConfirmed),
                    ) { Text("Done (${batch.remainingQuantity})") }
                }
            } else {
                Text("Batch complete", style = MaterialTheme.typography.labelMedium, color = StatusConfirmed, fontWeight = FontWeight.Bold)
            }
        }
    }
}
