package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.QrCodeCardView
import com.example.data.CanteenOrder
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.RefundState
import com.example.data.UiState
import com.example.ui.components.CompactOrderLayersSummary
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.PaymentMethodBadge
import com.example.ui.components.PaymentStateBadge
import com.example.ui.theme.JainAmber
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusSuspicious
import com.example.ui.theme.StatusUnverified

@Composable
fun StudentOrdersScreen(
    ordersState: UiState<List<CanteenOrder>>,
    trackedOrder: CanteenOrder?,
    onLookupOrder: (token: String, pin: String) -> Unit,
    onRequestRefund: (orderId: String, reason: String) -> Unit,
    onRateOrder: (orderId: String, rating: Int, note: String) -> Unit,
    onReorder: (CanteenOrder) -> Unit,
    onBrowseMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var qrOrder by remember { mutableStateOf<CanteenOrder?>(null) }
    var refundOrder by remember { mutableStateOf<CanteenOrder?>(null) }
    var refundReason by remember { mutableStateOf("") }
    var ratingOrder by remember { mutableStateOf<CanteenOrder?>(null) }
    var ratingStars by remember { mutableIntStateOf(5) }
    var ratingNote by remember { mutableStateOf("") }
    var lookupToken by remember { mutableStateOf("") }
    var lookupPin by remember { mutableStateOf("") }

    when (ordersState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStatePanel(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Could not load orders",
                    subtitle = ordersState.message,
                )
            }
        }
        is UiState.Success -> {
            val orders = ordersState.data
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "track_lookup_card") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Track Order Without Sign-In", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = lookupToken,
                                    onValueChange = { lookupToken = it.uppercase().take(10) },
                                    label = { Text("Token (SC-1234)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("track_token_input"),
                                )
                                OutlinedTextField(
                                    value = lookupPin,
                                    onValueChange = { lookupPin = it.filter(Char::isDigit).take(4) },
                                    label = { Text("4-Digit PIN") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.75f).testTag("track_pin_input"),
                                )
                            }
                            Button(
                                onClick = { onLookupOrder(lookupToken, lookupPin) },
                                enabled = lookupToken.isNotBlank() && lookupPin.length == 4,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("track_order_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Find Order Status")
                            }
                        }
                    }
                }

                if (orders.isEmpty() && trackedOrder == null) {
                    item(key = "empty_orders") {
                        EmptyStatePanel(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No orders yet",
                            subtitle = "Order from all 84 options to reserve your break slot and get a live QR token & tracking link.",
                            actionLabel = "Order Now",
                            onAction = onBrowseMenu,
                        )
                    }
                } else {
                    val orderedList = if (trackedOrder != null) {
                        listOf(trackedOrder) + orders.filterNot { it.id == trackedOrder.id }
                    } else orders
                    items(orderedList, key = { it.id }) { order ->
                        StudentOrderCard(
                            order = order,
                            onShowQr = { qrOrder = order },
                            onCopyTrackingLink = {
                                val link = order.trackingLink.ifBlank { "https://smartcanteen.app/track/${order.tokenCode}" }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Tracking Link", link))
                                Toast.makeText(context, "Tracking link copied", Toast.LENGTH_SHORT).show()
                            },
                            onRequestRefund = {
                                refundReason = ""
                                refundOrder = order
                            },
                            onRate = {
                                ratingStars = 5
                                ratingNote = ""
                                ratingOrder = order
                            },
                            onReorder = { onReorder(order) },
                        )
                    }
                }
            }
        }
    }

    qrOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { qrOrder = null },
            title = { Text("Collection QR Token") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QrCodeCardView(
                        payload = "SU|${order.tokenCode}|${order.pickupPin}",
                        contentDesc = "Collection QR code for token ${order.tokenCode}",
                        size = 200.dp,
                    )
                    Text(
                        order.tokenCode,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            "Pickup PIN: ${order.pickupPin}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    Text(
                        "${order.slotLabel} · ₹${order.totalAmountInr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { qrOrder = null }) { Text("Close") }
            },
        )
    }

    refundOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { refundOrder = null },
            title = { Text("Request Refund · ${order.tokenCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Amount: ₹${order.totalAmountInr}. Automated refunds apply where supported; otherwise our canteen owner handles manual UPI refunds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = refundReason,
                        onValueChange = { refundReason = it },
                        label = { Text("Reason for refund") },
                        placeholder = { Text("e.g., Paid twice / order rejected") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestRefund(order.id, refundReason)
                        refundOrder = null
                    }
                ) { Text("Submit Request") }
            },
            dismissButton = {
                TextButton(onClick = { refundOrder = null }) { Text("Cancel") }
            },
        )
    }

    ratingOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { ratingOrder = null },
            title = { Text("Rate Your Order · ${order.tokenCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { ratingStars = star }) {
                                Icon(
                                    imageVector = if (star <= ratingStars) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Rate $star stars",
                                    tint = JainAmber,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = ratingNote,
                        onValueChange = { ratingNote = it },
                        label = { Text("Optional feedback") },
                        placeholder = { Text("Fresh, warm, quick pickup...") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRateOrder(order.id, ratingStars, ratingNote)
                        ratingOrder = null
                    },
                    modifier = Modifier.testTag("submit_rating_button"),
                ) { Text("Submit Rating") }
            },
            dismissButton = {
                TextButton(onClick = { ratingOrder = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StudentOrderCard(
    order: CanteenOrder,
    onShowQr: () -> Unit,
    onCopyTrackingLink: () -> Unit,
    onRequestRefund: () -> Unit,
    onRate: () -> Unit,
    onReorder: () -> Unit,
) {
    val status = order.parsedOrderStatus()
    val refundState = order.parsedRefundState()
    val paymentMethod = order.parsedPaymentMethod()
    val progress = when (status) {
        OrderStatus.SUBMITTED -> 0.2f
        OrderStatus.RESCHEDULE_REQUIRED -> 0.3f
        OrderStatus.ACCEPTED -> 0.45f
        OrderStatus.PREPARING -> 0.65f
        OrderStatus.PARTIALLY_PREPARED -> 0.8f
        OrderStatus.DELAYED -> 0.65f
        OrderStatus.READY -> 0.92f
        OrderStatus.COLLECTED -> 1f
        OrderStatus.REJECTED -> 1f
    }
    val lifecycleMessage = when {
        refundState == RefundState.COMPLETED -> "Refund completed and confirmed by payment provider."
        status == OrderStatus.RESCHEDULE_REQUIRED -> "Late payment confirmed after slot expiry · Contact the canteen counter to reschedule or request a refund."
        status == OrderStatus.DELAYED -> "Order delayed slightly · Our kitchen team is prioritizing your pickup slot."
        status == OrderStatus.PARTIALLY_PREPARED -> "Partially prepared · Remaining items are being finished for ${order.slotLabel}."
        status == OrderStatus.SUBMITTED && !order.merchantConfirmed -> "Order submitted · Awaiting independent payment reconciliation before kitchen prep begins."
        status == OrderStatus.SUBMITTED -> "Payment confirmed · The canteen is reviewing your order."
        status == OrderStatus.ACCEPTED -> "Order accepted · Pickup confirmed for ${order.slotLabel}."
        status == OrderStatus.PREPARING -> "Preparing your food · The kitchen has started your order."
        status == OrderStatus.READY -> "Ready for pickup · Show token ${order.tokenCode} at the counter."
        status == OrderStatus.COLLECTED -> "Order collected · Hope you enjoyed your campus break!"
        else -> "Order rejected · View reason and refund options below."
    }

    val borderColor by animateColorAsState(
        targetValue = when (status) {
            OrderStatus.READY -> StatusConfirmed
            OrderStatus.RESCHEDULE_REQUIRED, OrderStatus.PARTIALLY_PREPARED -> StatusUnverified.copy(alpha = 0.7f)
            OrderStatus.REJECTED, OrderStatus.DELAYED -> StatusSuspicious.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(durationMillis = 400),
        label = "order_status_border",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.tokenCode}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (status == OrderStatus.READY) 2.dp else 1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = order.tokenCode,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "PIN ${order.pickupPin} · ${order.parsedCustomerType().displayLabel} · ${order.department}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OrderStatusBadge(status)
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = when (status) {
                    OrderStatus.REJECTED -> StatusSuspicious
                    OrderStatus.READY, OrderStatus.COLLECTED -> StatusConfirmed
                    else -> MaterialTheme.colorScheme.primary
                },
            )

            Text(
                text = lifecycleMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    order.slotLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "₹${order.totalAmountInr}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PaymentMethodBadge(paymentMethod)
                PaymentStateBadge(order.parsedPaymentState())
            }

            if (refundState != RefundState.NONE) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        "Refund: ${refundState.name.replace("_", " ")}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusUnverified,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (order.trackingLink.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = order.trackingLink,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onCopyTrackingLink, modifier = Modifier.testTag("copy_track_link_${order.tokenCode}")) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy tracking link", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (paymentMethod == PaymentMethod.PAYTM_UPI) {
                CompactOrderLayersSummary(order)
            }

            if (order.rating > 0L) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = JainAmber, modifier = Modifier.size(16.dp))
                    Text(
                        "Rated ${order.rating}/5" + if (order.ratingNote.isNotBlank()) " · \"${order.ratingNote}\"" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (status == OrderStatus.REJECTED && order.rejectionReason.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        "Rejected: ${order.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status != OrderStatus.REJECTED && status != OrderStatus.COLLECTED) {
                    Button(
                        onClick = onShowQr,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("show_token_qr_${order.tokenCode}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Collection QR")
                    }
                }
                if (status == OrderStatus.COLLECTED && order.rating == 0L) {
                    Button(
                        onClick = onRate,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rate_order_${order.tokenCode}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rate Meal")
                    }
                }
                if (status == OrderStatus.COLLECTED || status == OrderStatus.REJECTED) {
                    OutlinedButton(
                        onClick = onReorder,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reorder_${order.tokenCode}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reorder")
                    }
                }
                if (paymentMethod == PaymentMethod.PAYTM_UPI && (status == OrderStatus.REJECTED || status == OrderStatus.SUBMITTED) && refundState == RefundState.NONE) {
                    OutlinedButton(
                        onClick = onRequestRefund,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("request_refund_${order.tokenCode}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.CurrencyRupee, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refund")
                    }
                }
            }
        }
    }
}
