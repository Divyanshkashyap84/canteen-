package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BreakSlot
import com.example.data.CanteenOrder
import com.example.data.CanteenRole
import com.example.data.OrderStatus
import com.example.data.PaymentState
import com.example.data.StaffAccount
import com.example.data.StaffActivityEntry
import com.example.data.VerificationAudit
import com.example.data.allowedPermissions
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusConfirmedBright
import com.example.ui.theme.StatusSuspicious
import com.example.ui.theme.StatusUnverified
import com.example.ui.theme.StatusUnverifiedBg
import com.example.ui.theme.StatusUnverifiedBright

@Composable
private fun OpsSubHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun OwnerStaffManagementScreen(
    staffAccounts: List<StaffAccount>,
    activeStaff: StaffAccount?,
    activityLogs: List<StaffActivityEntry>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "staff_header") {
            OpsSubHeader("Staff Management & 8 Roles", onBack)
        }

        item(key = "staff_security_notice") {
            Surface(
                color = StatusUnverifiedBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusUnverified, modifier = Modifier.size(18.dp))
                    Text(
                        "Individual account RBAC active (${CanteenRole.entries.size} roles). Connect Supabase Auth to replace local evaluation credentials with per-staff hashed logins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusUnverified,
                    )
                }
            }
        }

        items(staffAccounts, key = { it.id }) { staff ->
            val isCurrent = activeStaff?.username.equals(staff.username, ignoreCase = true)
            val perms = staff.role.allowedPermissions()
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isCurrent) 1.5.dp else 1.dp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(staff.role.displayLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        if (isCurrent) {
                            Surface(color = StatusConfirmedBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "SIGNED IN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusConfirmed,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(staff.role.responsibility, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Account: ${staff.username}  ·  Shift: ${staff.shiftLabel}  ·  ${perms.size} permissions",
                        style = MaterialTheme.typography.labelSmall,
                        color = okColor,
                    )
                }
            }
        }

        item(key = "activity_logs") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Recent Staff Shift & Activity History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    if (activityLogs.isEmpty()) {
                        Text(
                            "Logins, order updates, payment confirmations, and slot changes are recorded here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        activityLogs.take(15).forEach { entry ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                "${entry.role.displayLabel} (${entry.username}) — ${entry.action}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerPaymentLedgerScreen(
    orders: List<CanteenOrder>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed
    val warnColor = if (isDark) StatusUnverifiedBright else StatusUnverified

    val confirmedTotal = remember(orders) {
        orders.filter { it.merchantConfirmed && it.parsedPaymentState() == PaymentState.CONFIRMED }
            .sumOf { it.totalAmountInr }
    }
    val pendingTotal = remember(orders) {
        orders.filter { !it.merchantConfirmed || it.parsedPaymentState() != PaymentState.CONFIRMED }
            .sumOf { it.totalAmountInr }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "ledger_header") {
            OpsSubHeader("UPI Payment Ledger & Settlements", onBack)
        }

        item(key = "upi_rule_card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("UPI-Only Policy Active", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "No cash-on-delivery or student wallet online. Orders are NEVER marked paid based only on a screenshot or UTR — server webhook or bank settlement confirmation is mandatory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "ledger_totals") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Verified UPI", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹$confirmedTotal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = okColor)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Awaiting Check", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹$pendingTotal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = warnColor)
                    }
                }
            }
        }

        if (orders.isEmpty()) {
            item(key = "ledger_empty") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("No UPI transactions recorded yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Live gateway webhook entries, settlements, and refunds will populate once connected to Vercel + Supabase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(orders, key = { it.id }) { order ->
                val confirmed = order.merchantConfirmed && order.parsedPaymentState() == PaymentState.CONFIRMED
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${order.tokenCode} · UPI", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "UTR: ${order.utrReference.ifBlank { "Pending" }} · ${order.slotLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("₹${order.totalAmountInr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (confirmed) "VERIFIED" else "UNVERIFIED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (confirmed) okColor else warnColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerInstitutionAnalyticsScreen(
    orders: List<CanteenOrder>,
    slots: List<BreakSlot>,
    auditLogs: List<VerificationAudit>,
    menuDishCount: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed
    val collectedCount = remember(orders) { orders.count { it.parsedOrderStatus() == OrderStatus.COLLECTED } }
    val verifiedRevenue = remember(orders) {
        orders.filter { it.merchantConfirmed && it.parsedPaymentState() == PaymentState.CONFIRMED }
            .sumOf { it.totalAmountInr }
    }
    val openSlots = remember(slots) { slots.count { it.bookable() } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "inst_header") {
            OpsSubHeader("Institution Dashboard & Analytics", onBack)
        }

        item(key = "inst_kpis") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Swaminarayan University Canteen Performance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Verified UPI Revenue: ₹$verifiedRevenue", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = okColor)
                    Text("Active Menu Dishes: $menuDishCount  ·  Open Break Slots: $openSlots / ${slots.size}", style = MaterialTheme.typography.bodySmall)
                    Text("Orders Collected: $collectedCount / ${orders.size}  ·  Audit Entries: ${auditLogs.size}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item(key = "peak_breaks_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Smart Break Demand & Slot Capacity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    slots.forEach { slot ->
                        val count = orders.count { it.slotId == slot.id }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(slot.windowText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "$count orders · ${slot.orderLimitLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (slot.bookable()) okColor else StatusSuspicious,
                            )
                        }
                    }
                }
            }
        }

        item(key = "collection_policy") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Duplicate-Collection Protection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Tokens transition to COLLECTED once and cannot be handed over twice. All handovers append to the audit log.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
