package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.QrCodeCardView
import com.example.data.AppMode
import com.example.data.CanteenOrder
import com.example.data.DishVariant
import com.example.data.ImageGroup
import com.example.data.MenuItem
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentState
import com.example.data.PaymentVerificationReport
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.HeartRose
import com.example.ui.theme.JainAmber
import com.example.ui.theme.SageAccent
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusPreparing
import com.example.ui.theme.StatusPreparingBg
import com.example.ui.theme.StatusSuspicious
import com.example.ui.theme.StatusSuspiciousBg
import com.example.ui.theme.StatusUnverified
import com.example.ui.theme.StatusUnverifiedBg
import com.example.ui.theme.VegGreen

fun drawableForImageGroup(group: ImageGroup): Int = when (group) {
    ImageGroup.HERO -> R.drawable.img_canteen_hero
    ImageGroup.SNACKS -> R.drawable.img_food_snacks
    ImageGroup.MEALS -> R.drawable.img_food_meals
    ImageGroup.BEVERAGES -> R.drawable.img_food_beverages
}

fun drawableForCategory(category: String?, fallback: ImageGroup): Int = when (category) {
    "Burgers" -> R.drawable.img_food_burger_1798219607017
    "Sandwiches" -> R.drawable.img_canteen_hero
    "Maggi", "Chinese", "Pulav", "Paratha" -> R.drawable.img_food_meals
    "Beverages", "Maska Bun" -> R.drawable.img_food_beverages
    "Vadapav & Dabeli", "Chaat", "Breakfast & Snacks", "Puff", "French Fries", "Momos" -> R.drawable.img_food_snacks
    else -> drawableForImageGroup(fallback)
}

@Composable
fun DishThumbnail(
    imageGroup: ImageGroup,
    contentDescription: String,
    modifier: Modifier = Modifier,
    category: String? = null,
) {
    val resId = drawableForCategory(category, imageGroup)
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
fun VegJainIndicators(jainAvailable: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .border(1.5.dp, VegGreen, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(VegGreen)
            )
        }
        if (jainAvailable) {
            Surface(
                color = JainAmber.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = "Jain",
                    color = JainAmber,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
fun PaymentStateBadge(state: PaymentState, modifier: Modifier = Modifier) {
    val (bg, fg, label, icon) = when (state) {
        PaymentState.CONFIRMED -> Quad(StatusConfirmedBg, StatusConfirmed, "Confirmed", Icons.Rounded.VerifiedUser)
        PaymentState.UNVERIFIED -> Quad(StatusUnverifiedBg, StatusUnverified, "Unverified", Icons.Rounded.PendingActions)
        PaymentState.SUSPICIOUS -> Quad(StatusSuspiciousBg, StatusSuspicious, "Suspicious", Icons.Rounded.WarningAmber)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(label, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun PaymentMethodBadge(method: PaymentMethod, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = StatusPreparingBg,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = StatusPreparing, modifier = Modifier.size(14.dp))
            Text("Prepaid UPI", color = StatusPreparing, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun AnimatedHeartButton(
    saved: Boolean,
    dishName: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (saved) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "heart_scale",
    )
    IconButton(
        onClick = onToggle,
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (saved) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (saved) "Remove $dishName from saved" else "Save $dishName",
            tint = if (saved) HeartRose else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(20.dp)
                .scale(scale),
        )
    }
}

@Composable
fun CampusQrPosterCard(
    modifier: Modifier = Modifier,
    payload: String = "https://susmartcanteen.app/order?campus=SU",
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = ForestPrimary),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = SageAccent,
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    text = "SWAMINARAYAN UNIVERSITY",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ForestPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Text(
                text = "Skip the Queue.\nScan & Order.",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
            ) {
                Box(modifier = Modifier.padding(10.dp)) {
                    QrCodeCardView(
                        payload = payload,
                        contentDesc = "Swaminarayan University Smart Canteen Ordering QR Poster",
                        size = 160.dp,
                    )
                }
            }
            Text(
                text = "SU SMART CANTEEN — POWERED BY DSCYBER",
                style = MaterialTheme.typography.labelSmall,
                color = SageAccent,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun OrderStatusBadge(status: OrderStatus, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (status) {
        OrderStatus.SUBMITTED -> Triple(StatusUnverifiedBg, StatusUnverified, "Submitted")
        OrderStatus.ACCEPTED -> Triple(StatusPreparingBg, StatusPreparing, "Accepted")
        OrderStatus.PREPARING -> Triple(StatusPreparingBg, StatusPreparing, "Preparing")
        OrderStatus.PARTIALLY_PREPARED -> Triple(StatusUnverifiedBg, StatusUnverified, "Partial Prep")
        OrderStatus.READY -> Triple(StatusConfirmedBg, StatusConfirmed, "Ready for Pickup")
        OrderStatus.COLLECTED -> Triple(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, "Collected")
        OrderStatus.DELAYED -> Triple(StatusSuspiciousBg, StatusSuspicious, "Delayed")
        OrderStatus.REJECTED -> Triple(StatusSuspiciousBg, StatusSuspicious, "Rejected")
        OrderStatus.RESCHEDULE_REQUIRED -> Triple(StatusUnverifiedBg, StatusUnverified, "Reschedule")
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun BrandTopBar(
    title: String,
    canteenOpen: Boolean,
    appMode: AppMode,
    isAdminLoggedIn: Boolean,
    onToggleAdminOrCustomer: () -> Unit,
    cartBadgeCount: Int = 0,
    onOpenCart: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    color = if (canteenOpen) StatusConfirmedBg else StatusSuspiciousBg,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (canteenOpen) StatusConfirmed else StatusSuspicious)
                        )
                        Text(
                            text = if (canteenOpen) "Open" else "Closed",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canteenOpen) StatusConfirmed else StatusSuspicious,
                        )
                    }
                }
            }
            Text(
                text = "Swaminarayan University × DSCYBER",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (appMode == AppMode.STUDENT && onOpenCart != null) {
                IconButton(
                    onClick = onOpenCart,
                    modifier = Modifier.testTag("top_bar_cart_button"),
                ) {
                    BadgedBox(
                        badge = {
                            if (cartBadgeCount > 0) Badge { Text("$cartBadgeCount") }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = "Open cart",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleAdminOrCustomer)
                    .testTag("mode_switch_button"),
                color = if (appMode == AppMode.OWNER) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (appMode == AppMode.OWNER) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Storefront,
                        contentDescription = if (appMode == AppMode.OWNER) "Sign out of admin portal" else "Open admin portal",
                        tint = if (appMode == AppMode.OWNER) MaterialTheme.colorScheme.onSecondary
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = when {
                            appMode == AppMode.OWNER -> "Sign Out"
                            isAdminLoggedIn -> "Console"
                            else -> "Admin"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (appMode == AppMode.OWNER) MaterialTheme.colorScheme.onSecondary
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
fun PaymentIntelligenceScorecard(
    report: PaymentVerificationReport,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text("7-Layer Evidence Check", style = MaterialTheme.typography.titleMedium)
                }
                PaymentStateBadge(report.overallState)
            }

            // Evidence Consistency Score (Explicitly NOT a probability of genuine payment)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Evidence Consistency Score",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "${report.evidenceConsistencyScore}/100",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                report.evidenceConsistencyScore >= 90 && !report.duplicateDetected -> StatusConfirmed
                                report.evidenceConsistencyScore >= 65 -> StatusUnverified
                                else -> StatusSuspicious
                            },
                        )
                    }
                    Text(
                        text = "Decision: ${report.decision.name.replace("_", " ")} · Not a probability of genuine payment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LayerRow(
                icon = Icons.Rounded.ReceiptLong,
                title = "1. OCR Extraction",
                detail = if (report.aiUsed) "₹${report.extractedAmountInr} · ${report.extractedStatus} · ${report.receiptScore}% legibility"
                else "Manual reference (${report.extractedUtr.ifBlank { "not entered" }})",
                ok = report.aiUsed && report.receiptScore >= 60,
                warn = !report.aiUsed,
            )
            LayerRow(
                icon = Icons.Rounded.ImageSearch,
                title = "2. Image Structure",
                detail = "${report.imageFormat} · ${report.imageDimensions} · Risk: ${report.imageRiskLevel}",
                ok = report.imageRiskLevel == "LOW",
                warn = report.imageRiskLevel == "MEDIUM",
            )
            LayerRow(
                icon = Icons.Rounded.Shield,
                title = "3. Metadata Inspection",
                detail = "Status: ${report.metadataStatus} (missing metadata is neutral, never rejected)",
                ok = true,
                warn = false,
            )
            LayerRow(
                icon = Icons.Rounded.ErrorOutline,
                title = "4. Duplicate Detection",
                detail = when {
                    report.duplicateUtrFound -> "Reused transaction reference detected"
                    report.duplicateHashFound -> "Exact duplicate screenshot SHA-256 detected"
                    report.similarImageDetected -> "Visually similar screenshot detected (dHash)"
                    else -> "No exact or perceptual duplicate found"
                },
                ok = !report.duplicateDetected,
                warn = false,
            )
            LayerRow(
                icon = Icons.Rounded.Payments,
                title = "5. AI Visual Analysis",
                detail = if (report.aiUsed) "Visual anomaly signal: ${report.imageRiskLevel} (prompt-injection hardened)"
                else "Screenshot not analyzed by vision model",
                ok = report.aiUsed && report.imageRiskLevel == "LOW",
                warn = !report.aiUsed || report.imageRiskLevel == "MEDIUM",
            )
            LayerRow(
                icon = Icons.Rounded.CheckCircle,
                title = "6. Order Consistency (Paise)",
                detail = buildString {
                    append(if (report.reconciledExactAmount) "Amount OK" else "Amount mismatch")
                    append(" · ")
                    append(if (report.reconciledUtrFormat) "Ref OK" else "Ref missing/weak")
                    append(" · ")
                    append(if (report.reconciledRecipient) "Recipient OK" else "Check payee")
                },
                ok = report.fullyReconciled,
                warn = report.reconciledUtrFormat && !report.reconciledRecipient,
            )
            LayerRow(
                icon = Icons.Rounded.VerifiedUser,
                title = "7. Independent Confirmation",
                detail = "Awaiting authorized merchant reconciliation (screenshot never confirms payment)",
                ok = false,
                warn = true,
            )

            if (report.reasonCodes.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = "Codes: ${report.reasonCodes.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = report.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun LayerRow(
    icon: ImageVector,
    title: String,
    detail: String,
    ok: Boolean,
    warn: Boolean,
) {
    val tint = when {
        ok -> StatusConfirmed
        warn -> StatusUnverified
        else -> StatusSuspicious
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            color = tint.copy(alpha = 0.14f),
            shape = CircleShape,
            modifier = Modifier.size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CompactOrderLayersSummary(order: CanteenOrder, modifier: Modifier = Modifier) {
    val codes = order.parsedReasonCodes()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "${order.parsedPaymentApp().displayName} · Ref: ${order.utrReference.ifBlank { "Not provided" }} · Consistency: ${order.evidenceConsistencyScore}/100",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Meta: ${order.metadataStatus} · Risk: ${order.layerImageRisk} · Dup: ${when { order.similarImageDetected -> "SIMILAR"; order.layerDuplicateFlag -> "EXACT"; else -> "No" }} · Layer-7: ${if (order.merchantConfirmed) "Confirmed" else "Awaiting"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (codes.isNotEmpty()) {
            Text(
                text = "Decision: ${order.parsedDecision().name} (${codes.joinToString(", ")})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (order.verificationNotes.isNotBlank()) {
            Text(
                text = order.verificationNotes,
                style = MaterialTheme.typography.bodySmall,
                color = if (order.parsedPaymentState() == PaymentState.SUSPICIOUS) StatusSuspicious else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (order.reviewNotes.isNotBlank()) {
            Text(
                text = "Admin note: ${order.reviewNotes}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = StatusUnverified,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DishCustomizationSheet(
    item: MenuItem,
    onDismiss: () -> Unit,
    onAddConfirmed: (variantLabel: String, variantDelta: Int, addCheese: Boolean, jainPrep: Boolean, extraChutney: Boolean, spiceLevel: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val variants = remember(item) {
        val parsed = item.parsedVariants()
        if (parsed.isNotEmpty()) parsed else listOf(DishVariant("Regular", 0))
    }
    var selectedVariant by remember(item) { mutableStateOf(variants.first()) }
    var addCheese by remember(item) { mutableStateOf(false) }
    var jainPrep by remember(item) { mutableStateOf(false) }
    var extraChutney by remember(item) { mutableStateOf(false) }
    var spiceLevel by remember(item) { mutableStateOf("Medium") }

    val unitPrice = item.priceInr.toInt() +
        selectedVariant.priceDeltaInr +
        (if (addCheese) 20 else 0) +
        (if (extraChutney) 10 else 0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Animated live dish construction preview matching dish category
            DishConstructionPreview(category = item.category)

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DishThumbnail(
                    imageGroup = item.parsedImageGroup(),
                    contentDescription = item.name,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    VegJainIndicators(item.jainAvailable)
                    Spacer(Modifier.height(4.dp))
                    Text(item.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${item.category} · ${item.prepMinutes} min prep",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (variants.size > 1) {
                Text("Choose Variant", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    variants.forEach { variant ->
                        FilterChip(
                            selected = selectedVariant == variant,
                            onClick = { selectedVariant = variant },
                            label = {
                                val deltaText = if (variant.priceDeltaInr > 0) " (+₹${variant.priceDeltaInr})" else ""
                                Text("${variant.label}$deltaText")
                            },
                        )
                    }
                }
            }

            Text("Spice Level", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Mild", "Medium", "Spicy").forEach { level ->
                    FilterChip(
                        selected = spiceLevel == level,
                        onClick = { spiceLevel = level },
                        label = { Text(level) },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AddOnSwitchRow("Extra Cheese (+₹20)", addCheese) { addCheese = it }
            AddOnSwitchRow("Extra Mint Chutney (+₹10)", extraChutney) { extraChutney = it }
            if (item.jainAvailable) {
                AddOnSwitchRow("Jain Preparation (No Onion/Garlic)", jainPrep) { jainPrep = it }
            }

            Button(
                onClick = {
                    onAddConfirmed(
                        selectedVariant.label,
                        selectedVariant.priceDeltaInr,
                        addCheese,
                        jainPrep,
                        extraChutney,
                        spiceLevel,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_add_dish_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Add to Cart · ₹$unitPrice", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun AddOnSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun QuantityStepper(
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.testTag("qty_dec_button"),
            ) {
                Icon(
                    Icons.Rounded.Remove,
                    contentDescription = "Decrease quantity",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = "$quantity",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.width(20.dp),
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier.testTag("qty_inc_button"),
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Increase quantity",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(14.dp)) {
                Text(actionLabel)
            }
        }
    }
}
