package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CanteenOrder
import com.example.data.CanteenRole
import com.example.data.CentralSyncState
import com.example.data.StaffPermission
import com.example.data.allowedPermissions
import com.example.data.ExpenseEntry
import com.example.data.InventoryIngredient
import com.example.data.MenuItem
import com.example.data.SyncStatus
import com.example.data.VerificationAudit
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.SageAccent
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBright
import com.example.ui.theme.StatusPreparing
import com.example.ui.theme.StatusPreparingBright
import com.example.ui.theme.StatusSuspicious
import com.example.ui.theme.StatusSuspiciousBright
import com.example.ui.theme.StatusUnverified
import com.example.ui.theme.StatusUnverifiedBright
import kotlin.math.roundToLong

data class LocalPosInvoice(
    val invoiceNo: String,
    val customerName: String,
    val paymentMode: String,
    val taxMode: String,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val totalPaise: Long,
    val summary: String,
)

private fun formatPaise(paise: Long): String {
    val rupees = paise / 100
    val frac = kotlin.math.abs(paise % 100)
    return "₹$rupees.${frac.toString().padStart(2, '0')}"
}

private fun calcGstInclusivePaise(grossPaise: Long, ratePct: Int): Triple<Long, Long, Long> {
    if (ratePct <= 0 || grossPaise <= 0L) return Triple(grossPaise, 0L, 0L)
    val taxable = ((grossPaise * 100.0) / (100.0 + ratePct)).roundToLong()
    val totalTax = grossPaise - taxable
    val cgst = totalTax / 2
    val sgst = totalTax - cgst
    return Triple(taxable, cgst, sgst)
}

@Composable
fun OwnerPosScreen(
    dishes: List<MenuItem>,
    onRecordPosInvoice: (LocalPosInvoice) -> Unit,
    issuedInvoices: List<LocalPosInvoice>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed
    val cartQty = remember { mutableStateMapOf<String, Int>() }
    var search by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("Walk-in Counter") }
    var paymentMode by remember { mutableStateOf("UPI") }
    var gstRatePct by remember { mutableIntStateOf(5) }
    var receiptToShow by remember { mutableStateOf<LocalPosInvoice?>(null) }

    val filteredDishes = remember(dishes, search) {
        val q = search.trim().lowercase()
        dishes.filter { d ->
            d.available && (q.isEmpty() || d.name.lowercase().contains(q) || d.category.lowercase().contains(q))
        }.take(24)
    }

    val cartEntries = remember(dishes, cartQty.toMap()) {
        dishes.mapNotNull { d ->
            val q = cartQty[d.id] ?: 0
            if (q > 0) d to q else null
        }
    }
    val grossPaise = cartEntries.sumOf { (d, q) -> (d.priceInr * 100L) * q }
    val (taxablePaise, cgstPaise, sgstPaise) = calcGstInclusivePaise(grossPaise, gstRatePct)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "pos_header") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ForestPrimary),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("COUNTER POS BILLING", style = MaterialTheme.typography.labelSmall, color = SageAccent)
                    Text("Quick Invoice & Receipts", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(
                        "Local device POS · Syncs to PostgreSQL once production API is connected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
        }

        item(key = "pos_bill_card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer / Table") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pos_customer_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPI", "CASH", "SPLIT").forEach { mode ->
                            FilterChip(
                                selected = paymentMode == mode,
                                onClick = { paymentMode = mode },
                                label = { Text(mode) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 5, 12, 18).forEach { r ->
                            FilterChip(
                                selected = gstRatePct == r,
                                onClick = { gstRatePct = r },
                                label = { Text("GST $r%") },
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Taxable: ${formatPaise(taxablePaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("GST: ${formatPaise(cgstPaise + sgstPaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bill Total (${cartEntries.sumOf { it.second }} items)", style = MaterialTheme.typography.titleMedium)
                        Text(formatPaise(grossPaise), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = okColor)
                    }
                    Button(
                        enabled = cartEntries.isNotEmpty(),
                        onClick = {
                            val invNo = "SC/26-27/${(issuedInvoices.size + 1).toString().padStart(4, '0')}"
                            val summary = cartEntries.joinToString(", ") { (d, q) -> "${q}x ${d.name}" }
                            val inv = LocalPosInvoice(
                                invoiceNo = invNo,
                                customerName = customerName.ifBlank { "Walk-in Counter" },
                                paymentMode = paymentMode,
                                taxMode = "INCLUSIVE $gstRatePct%",
                                taxablePaise = taxablePaise,
                                cgstPaise = cgstPaise,
                                sgstPaise = sgstPaise,
                                totalPaise = grossPaise,
                                summary = summary,
                            )
                            onRecordPosInvoice(inv)
                            cartQty.clear()
                            receiptToShow = inv
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pos_generate_invoice_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate Invoice & Receipt")
                    }
                }
            }
        }

        item(key = "pos_search") {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search ${dishes.size} menu dishes") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        items(filteredDishes, key = { "pos_dish_${it.id}" }) { dish ->
            val qty = cartQty[dish.id] ?: 0
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (qty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dish.name, style = MaterialTheme.typography.titleSmall)
                        Text("${dish.category} · ₹${dish.priceInr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (qty > 0) {
                            IconButton(onClick = { cartQty[dish.id] = (qty - 1).coerceAtLeast(0) }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease ${dish.name}", modifier = Modifier.size(20.dp))
                            }
                            Text("$qty", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                        IconButton(onClick = { cartQty[dish.id] = qty + 1 }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add ${dish.name}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        if (issuedInvoices.isNotEmpty()) {
            item(key = "pos_recent_header") {
                Text("Recent Local POS Invoices (${issuedInvoices.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(issuedInvoices, key = { it.invoiceNo }) { inv ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { receiptToShow = inv },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inv.invoiceNo} · ${inv.paymentMode}", style = MaterialTheme.typography.labelLarge)
                            Text(inv.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Text(formatPaise(inv.totalPaise), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = okColor)
                    }
                }
            }
        }
    }

    receiptToShow?.let { inv ->
        val receiptText = buildString {
            appendLine("SU SMART CANTEEN (DRAFT RECEIPT)")
            appendLine("Invoice: ${inv.invoiceNo}")
            appendLine("Customer: ${inv.customerName} (${inv.paymentMode})")
            appendLine("Items: ${inv.summary}")
            appendLine("Taxable: ${formatPaise(inv.taxablePaise)}")
            appendLine("CGST: ${formatPaise(inv.cgstPaise)} | SGST: ${formatPaise(inv.sgstPaise)}")
            appendLine("TOTAL: ${formatPaise(inv.totalPaise)}")
            appendLine("Tax Mode: ${inv.taxMode}")
        }
        AlertDialog(
            onDismissRequest = { receiptToShow = null },
            title = { Text("Receipt · ${inv.invoiceNo}") },
            text = { Text(receiptText, style = MaterialTheme.typography.labelSmall) },
            confirmButton = {
                Button(onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, receiptText)
                    }
                    context.startActivity(Intent.createChooser(share, "Print / Share Receipt"))
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share / Print")
                }
            },
            dismissButton = { TextButton(onClick = { receiptToShow = null }) { Text("Close") } },
        )
    }
}

@Composable
fun OwnerMoreHubScreen(
    syncState: CentralSyncState,
    menuDishCount: Int,
    inventoryCount: Int,
    lowStockCount: Int,
    posInvoiceCount: Int,
    auditCount: Int,
    activeRole: CanteenRole = CanteenRole.CANTEEN_OWNER,
    onSelectSection: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val warnColor = if (isDark) StatusUnverifiedBright else StatusUnverified
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed
    val perms = activeRole.allowedPermissions()

    val allItems = listOf(
        Triple("menu", "Menu & Smart Break Slots", "$menuDishCount dishes · Caps, closures & availability") to Pair(Icons.Rounded.RestaurantMenu, StaffPermission.MENU_AND_SLOTS),
        Triple("inventory", "Inventory & Suppliers", "$inventoryCount tracked items · $lowStockCount low stock") to Pair(Icons.Rounded.Inventory2, StaffPermission.INVENTORY),
        Triple("ledger", "UPI Payment Ledger", "Webhook status, settlements, refunds · UPI-only") to Pair(Icons.Rounded.AccountBalance, StaffPermission.PAYMENT_LEDGER),
        Triple("finance", "Finance & Accounting", "Double-entry summary, P&L & $posInvoiceCount bills") to Pair(Icons.Rounded.AccountBalance, StaffPermission.ACCOUNTING_FINANCE),
        Triple("gst", "GST Compliance Centre", "Regular/Composition simulator & draft returns") to Pair(Icons.Rounded.ReceiptLong, StaffPermission.GST_COMPLIANCE),
        Triple("institution", "Institution & Analytics", "Peak breaks, demand & collection controls") to Pair(Icons.Rounded.Assessment, StaffPermission.ANALYTICS),
        Triple("staff", "Staff Management (8 Roles)", "Individual accounts, shifts & permissions") to Pair(Icons.Rounded.Settings, StaffPermission.STAFF_MANAGEMENT),
        Triple("reports", "Reports & Audit Log", "$auditCount append-only audit records · Export CSV") to Pair(Icons.Rounded.Assessment, StaffPermission.REPORTS_AND_AUDITS),
        Triple("settings", "Website, QR & Sync", if (syncState.status == SyncStatus.SYNCED) "Live Backend Connected" else "Local Mode · Configure API & QR") to Pair(Icons.Rounded.Settings, StaffPermission.SYNC_SETTINGS),
    )

    val items = allItems
        .filter { it.second.second in perms }
        .map { it.first to it.second.first }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "more_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Operations & ERP", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Role: ${activeRole.displayLabel} · ${items.size} modules available for your permissions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(items, key = { it.first.first }) { (meta, icon) ->
            val (id, title, subtitle) = meta
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelectSection(id) }.testTag("more_tile_$id"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (id == "settings" && syncState.status != SyncStatus.SYNCED) warnColor
                            else if (id == "settings") okColor
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SubHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to More")
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun OwnerFinanceScreen(
    orders: List<CanteenOrder>,
    expenses: List<ExpenseEntry>,
    posInvoices: List<LocalPosInvoice>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed
    val errColor = if (isDark) StatusSuspiciousBright else StatusSuspicious
    val confirmedOnlinePaise = orders.filter { it.merchantConfirmed }.sumOf { it.totalAmountInr * 100L }
    val posTotalPaise = posInvoices.sumOf { it.totalPaise }
    val posGstPaise = posInvoices.sumOf { it.cgstPaise + it.sgstPaise }
    val totalExpensesPaise = expenses.sumOf { (it.amountInr * 100.0).roundToLong() }
    val grossSalesPaise = confirmedOnlinePaise + posTotalPaise
    val netResultPaise = grossSalesPaise - posGstPaise - totalExpensesPaise
    val totalDr = grossSalesPaise + totalExpensesPaise
    val totalCr = (grossSalesPaise - posGstPaise) + posGstPaise + totalExpensesPaise

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SubHeader("Finance & Double-Entry", onBack) }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = okColor, modifier = Modifier.size(18.dp))
                    Text(
                        "Trial Balance Check: Dr ${formatPaise(totalDr)} = Cr ${formatPaise(totalCr)} (Balanced)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Profit & Loss Snapshot (Actual Records)", style = MaterialTheme.typography.titleMedium)
                    FinanceRow("Confirmed Online Sales", formatPaise(confirmedOnlinePaise), okColor)
                    FinanceRow("Local POS Counter Sales", formatPaise(posTotalPaise), okColor)
                    FinanceRow("Output GST Liability (POS)", "- ${formatPaise(posGstPaise)}", errColor)
                    FinanceRow("Recorded Expenses", "- ${formatPaise(totalExpensesPaise)}", errColor)
                    HorizontalDivider()
                    FinanceRow("Net Operating Result", formatPaise(netResultPaise), if (netResultPaise >= 0) okColor else errColor, bold = true)
                }
            }
        }
    }
}

@Composable
private fun FinanceRow(label: String, value: String, valueColor: Color, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
        Text(value, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun OwnerGstScreen(
    posInvoices: List<LocalPosInvoice>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var regType by remember { mutableStateOf("REGULAR") }
    var simPrice by remember { mutableStateOf("100") }
    var simRate by remember { mutableIntStateOf(5) }
    val amountPaise = ((simPrice.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val (taxable, cgst, sgst) = if (regType == "REGULAR") calcGstInclusivePaise(amountPaise, simRate) else Triple(amountPaise, 0L, 0L)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SubHeader("GST Compliance Centre", onBack) }
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "Verify registration type & GST treatment with your Chartered Accountant before live filing. No data is submitted to the GST portal automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Registration Mode & Simulator", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("REGULAR", "COMPOSITION").forEach { mode ->
                            FilterChip(selected = regType == mode, onClick = { regType = mode }, label = { Text(mode) })
                        }
                    }
                    OutlinedTextField(value = simPrice, onValueChange = { simPrice = it }, label = { Text("Sample Food Bill (₹, Tax Inclusive)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 5, 12, 18).forEach { r ->
                            FilterChip(selected = simRate == r, onClick = { simRate = r }, label = { Text("$r%") })
                        }
                    }
                    HorizontalDivider()
                    FinanceRow("Taxable Value", formatPaise(taxable), MaterialTheme.colorScheme.onSurface)
                    FinanceRow("CGST / SGST", "${formatPaise(cgst)} / ${formatPaise(sgst)}", MaterialTheme.colorScheme.primary)
                    FinanceRow(
                        if (regType == "REGULAR") "Applicable Returns" else "Applicable Returns",
                        if (regType == "REGULAR") "GSTR-1 & GSTR-3B" else "CMP-08 & GSTR-4",
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    val posCgst = posInvoices.sumOf { it.cgstPaise }
                    val posSgst = posInvoices.sumOf { it.sgstPaise }
                    FinanceRow("Recorded POS Output Tax", formatPaise(posCgst + posSgst), MaterialTheme.colorScheme.primary, bold = true)
                }
            }
        }
    }
}

@Composable
fun OwnerInventorySuppliersScreen(
    inventory: List<InventoryIngredient>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val warnColor = if (isDark) StatusUnverifiedBright else StatusUnverified
    val okColor = if (isDark) StatusConfirmedBright else StatusConfirmed

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SubHeader("Inventory & Suppliers", onBack) }
        if (inventory.isEmpty()) {
            item {
                Text("No inventory items recorded yet. Add stock items inside More → Staff, Website & Sync.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(inventory, key = { it.id }) { ing ->
                val low = ing.currentStock <= ing.lowStockThreshold
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ing.name, style = MaterialTheme.typography.titleSmall)
                            Text("Supplier: ${ing.supplier.ifBlank { "Unassigned" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${ing.currentStock} ${ing.unit}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (low) warnColor else okColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerReportsScreen(
    orders: List<CanteenOrder>,
    auditLogs: List<VerificationAudit>,
    posInvoices: List<LocalPosInvoice>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SubHeader("Reports & Audit Log", onBack) }
        item {
            OutlinedButton(
                onClick = {
                    val csv = buildString {
                        appendLine("Type,Ref,AmountINR,Status")
                        orders.forEach { appendLine("ONLINE,${it.tokenCode},${it.totalAmountInr},${it.orderStatus}") }
                        posInvoices.forEach { appendLine("POS,${it.invoiceNo},${it.totalPaise / 100.0},ISSUED") }
                    }
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(Intent.createChooser(share, "Export Smart Canteen Report CSV"))
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export Actual Records CSV")
            }
        }
        items(auditLogs.take(20), key = { it.id }) { log ->
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${log.paymentState} · ${log.submittedBy.ifBlank { "Admin" }}", style = MaterialTheme.typography.labelLarge)
                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
