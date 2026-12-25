package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.QrCodeCardView
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import com.example.data.BreakSlot
import com.example.data.CampusDepartments
import com.example.data.CartEntry
import com.example.data.CustomerIdentity
import com.example.data.LocalizedCopy
import com.example.data.MerchantSettings
import com.example.data.PaymentApp
import com.example.data.SlotReservation
import com.example.ui.components.CustomerIdentificationCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PaymentIntelligenceScorecard
import com.example.ui.components.QuantityStepper
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusSuspicious
import com.example.ui.theme.StatusUnverified
import com.example.ui.theme.StatusUnverifiedBg
import com.example.viewmodel.VerificationUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentCartScreen(
    cart: List<CartEntry>,
    slots: List<BreakSlot>,
    settings: MerchantSettings,
    savedIdentity: CustomerIdentity,
    copy: LocalizedCopy,
    selectedDepartment: String,
    selectedSlotId: String?,
    selectedPaymentApp: PaymentApp,
    activeReservation: SlotReservation?,
    utrInput: String,
    receiptUri: Uri?,
    verificationState: VerificationUiState,
    isSubmittingOrder: Boolean,
    onDepartmentChange: (String) -> Unit,
    onSlotSelect: (String) -> Unit,
    onPaymentAppChange: (PaymentApp) -> Unit,
    onReservationExpired: () -> Unit,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onClearCart: () -> Unit,
    onUtrChange: (String) -> Unit,
    onReceiptPicked: (Uri?) -> Unit,
    onRunVerification: (Context) -> Unit,
    onSubmitPrepaidOrder: (CustomerIdentity) -> Unit,
    onBrowseMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showPayQrDialog by remember { mutableStateOf(false) }
    var draftIdentity by remember { mutableStateOf(savedIdentity) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeReservation?.reservationId, activeReservation?.expiresAtMs) {
        val res = activeReservation ?: return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            if (res.isExpired(nowMs)) {
                onReservationExpired()
                break
            }
            delay(1000L)
        }
    }

    LaunchedEffect(savedIdentity) {
        if (draftIdentity.fullName.isBlank() && savedIdentity.fullName.isNotBlank()) {
            draftIdentity = savedIdentity
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> onReceiptPicked(uri) },
    )

    if (cart.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStatePanel(
                icon = Icons.Rounded.ShoppingCart,
                title = "Your canteen cart is empty",
                subtitle = "Browse all 84 menu options across 14 categories and reserve a break-time slot.",
                actionLabel = "Browse Menu",
                onAction = onBrowseMenu,
            )
        }
        return
    }

    val totalInr = remember(cart) { cart.sumOf { it.lineTotalInr } }
    val activeSlots = remember(slots, selectedDepartment) {
        val exact = slots.filter { it.department == selectedDepartment || it.department == "All Departments" }
        exact.ifEmpty { slots }
    }
    val chosenSlot = activeSlots.find { it.id == selectedSlotId } ?: activeSlots.firstOrNull { it.bookable() }
    val upiLink = remember(settings, totalInr) {
        "upi://pay?pa=${Uri.encode(settings.upiVpa)}&pn=${Uri.encode(settings.canteenName)}&am=$totalInr&cu=INR&tn=${Uri.encode("Smart Canteen Prepaid Order")}"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Editorial Checkout Header
        item(key = "checkout_headline_card") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = copy.checkoutTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = copy.noAccountRequired,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Step 1: Order Items
        item(key = "cart_items_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("1. Your Order (${cart.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = onClearCart, modifier = Modifier.testTag("clear_cart_button")) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear cart", tint = StatusSuspicious)
                        }
                    }
                    cart.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.item.name, style = MaterialTheme.typography.titleSmall)
                                val custom = entry.customizationSummary()
                                if (custom.isNotEmpty()) {
                                    Text(custom, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "₹${entry.lineTotalInr}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            QuantityStepper(
                                quantity = entry.quantity,
                                onDecrement = { onDecrement(entry.key) },
                                onIncrement = { onIncrement(entry.key) },
                            )
                        }
                        if (idx < cart.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Item subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹$totalInr", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Packaging fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹0", style = MaterialTheme.typography.bodySmall, color = StatusConfirmed)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Platform fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹0", style = MaterialTheme.typography.bodySmall, color = StatusConfirmed)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(copy.totalPayable, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "₹$totalInr",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // Step 2: Break-Time Pickup Slot
        item(key = "slot_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("2. Select Break-Time Pickup Slot", style = MaterialTheme.typography.titleMedium)
                    if (activeReservation != null && activeReservation.active && !activeReservation.isExpired(nowMs)) {
                        val secsLeft = activeReservation.remainingSeconds(nowMs)
                        val mins = secsLeft / 60
                        val secs = secsLeft % 60
                        Surface(
                            color = StatusUnverifiedBg,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = StatusUnverified, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Checkout session active: ${"%02d:%02d".format(mins, secs)} — unlimited slot ordering.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusUnverified,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CampusDepartments.ALL) { dept ->
                            FilterChip(
                                selected = selectedDepartment == dept,
                                onClick = { onDepartmentChange(dept) },
                                label = { Text(dept) },
                            )
                        }
                    }
                    activeSlots.forEach { slot ->
                        val isSelected = chosenSlot?.id == slot.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = slot.bookable()) { onSlotSelect(slot.id) },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${slot.label} · ${slot.department}", style = MaterialTheme.typography.titleSmall)
                                    Text(slot.windowText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = if (slot.bookable()) slot.orderLimitLabel() else slot.parsedStatus().displayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (slot.bookable()) StatusConfirmed else StatusSuspicious,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Step 3: Customer Identification (No Google Sign-In, No Password)
        item(key = "customer_id_card") {
            CustomerIdentificationCard(
                identity = draftIdentity,
                onIdentityChange = { draftIdentity = it },
                headerTitle = "3. Customer Identification",
                showValidationHint = true,
            )
        }

        // Step 4: Prepaid UPI / Paytm Payment Only
        item(key = "upi_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("4. Prepaid UPI Payment", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Choose your preferred UPI app. Prices are locked in integer paise and verified against the canteen catalog.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PaymentApp.entries.forEach { app ->
                            FilterChip(
                                selected = selectedPaymentApp == app,
                                onClick = { onPaymentAppChange(app) },
                                label = { Text(app.displayName) },
                                modifier = Modifier.testTag("payment_app_chip_${app.name.lowercase()}"),
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(settings.canteenName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(settings.upiVpa, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("UPI ID", settings.upiVpa))
                                    Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("copy_upi_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID")
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(upiLink)).apply {
                                    setPackage(selectedPaymentApp.packageHint)
                                }
                                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(upiLink))
                                try {
                                    context.startActivity(targeted)
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(fallback)
                                    } catch (_: Exception) {
                                        showPayQrDialog = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_paytm_upi_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pay ₹$totalInr via ${selectedPaymentApp.displayName}")
                        }
                        OutlinedButton(
                            onClick = { showPayQrDialog = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("show_upi_qr_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR")
                        }
                    }
                }
            }
        }

        // Step 5: Upload Screenshot + UTR + 5-Layer Verification
        item(key = "receipt_upload_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("5. Payment Evidence & 7-Layer Check", style = MaterialTheme.typography.titleMedium)
                    Surface(
                        color = StatusUnverifiedBg,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "Screenshot submission does not itself confirm payment. Independent merchant reconciliation is mandatory before kitchen prep starts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusUnverified,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                        )
                    }
                    // Truthful 6-stage verification status strip reflecting real state
                    val stageLabel = when (verificationState) {
                        is VerificationUiState.Idle -> if (receiptUri != null) "Stage 2/6 · Screenshot selected — ready to analyze" else "Stage 1/6 · Waiting for screenshot or UTR"
                        is VerificationUiState.Analyzing -> "Stage 4/6 · Checking signature, dHash, metadata & AI OCR..."
                        is VerificationUiState.Verified -> "Stage 5/6 · ${verificationState.report.decision.name.replace("_", " ")} (Awaiting Layer-7 confirmation)"
                        is VerificationUiState.Error -> "Analysis blocked — please review message below"
                    }
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("pick_receipt_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (receiptUri == null) "Select UPI Screenshot (PNG/JPEG/WebP, max 10 MB)" else "Change Screenshot")
                    }

                    if (receiptUri != null) {
                        AsyncImage(
                            model = receiptUri,
                            contentDescription = "Selected payment receipt screenshot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }

                    OutlinedTextField(
                        value = utrInput,
                        onValueChange = onUtrChange,
                        label = { Text("12-digit UTR / UPI Ref ID") },
                        placeholder = { Text("Auto-filled from screenshot or type here") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("utr_input_field"),
                    )

                    Button(
                        onClick = { onRunVerification(context) },
                        enabled = verificationState !is VerificationUiState.Analyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("analyze_receipt_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    ) {
                        if (verificationState is VerificationUiState.Analyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Running 7-Layer Analysis...")
                        } else {
                            Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run 7-Layer Evidence Check")
                        }
                    }

                    when (verificationState) {
                        is VerificationUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = verificationState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                )
                            }
                        }
                        is VerificationUiState.Verified -> {
                            PaymentIntelligenceScorecard(verificationState.report)
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Submit Prepaid Order
        item(key = "submit_order_section") {
            val verified = verificationState is VerificationUiState.Verified
            val idValid = draftIdentity.isValid()
            val canSubmit = verified && idValid && chosenSlot != null && !isSubmittingOrder
            Button(
                onClick = { onSubmitPrepaidOrder(draftIdentity) },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("submit_order_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (isSubmittingOrder) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            !idValid -> "Complete Customer Details Above"
                            !verified -> "Verify Prepaid UPI Receipt to Order"
                            else -> "${copy.continueToPayment} · ₹$totalInr"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showPayQrDialog) {
        AlertDialog(
            onDismissRequest = { showPayQrDialog = false },
            title = { Text("Scan Prepaid UPI / Paytm QR") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QrCodeCardView(
                        payload = upiLink,
                        contentDesc = "Paytm UPI QR for rupees $totalInr",
                        size = 200.dp,
                    )
                    Text("Amount: ₹$totalInr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(settings.upiVpa, style = MaterialTheme.typography.labelSmall)
                    Surface(color = StatusUnverifiedBg, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            "After paying, upload the screenshot above for 7-layer evidence check. Screenshot submission does not itself confirm payment.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusUnverified,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPayQrDialog = false }) { Text("Done") }
            },
        )
    }
}
