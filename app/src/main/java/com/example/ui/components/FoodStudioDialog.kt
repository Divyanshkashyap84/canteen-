package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DishVariant
import com.example.data.LocalizedCopy
import com.example.data.MenuItem
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.SageAccent
import com.example.ui.theme.StatusConfirmed
import kotlinx.coroutines.delay

/**
 * Full-screen Smart Canteen Food Studio:
 * - 450ms smooth expansion entrance
 * - Studio Photo ↔ Interactive Build view switcher
 * - Assembled (600ms) ↔ Ingredient view (650ms) explosion toggle
 * - Direct 4-burger variant switcher (₹80 / ₹90 / ₹110 / ₹130) when viewing any Burger
 * - Live Cheese/Veggie/Chutney layer updates (250ms)
 * - Quantity stepper with 180ms animated price counter + add confirmation pulse
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodStudioDialog(
    initialItem: MenuItem,
    allDishes: List<MenuItem>,
    copy: LocalizedCopy,
    onDismiss: () -> Unit,
    onAddConfirmed: (
        item: MenuItem,
        variantLabel: String,
        variantDelta: Int,
        addCheese: Boolean,
        jainPrep: Boolean,
        extraChutney: Boolean,
        spiceLevel: String,
        quantity: Int,
    ) -> Unit,
) {
    // Allow seamless switching between the 4 actual burger variants right inside Food Studio
    val burgerSiblings = remember(initialItem, allDishes) {
        if (initialItem.category == "Burgers") {
            allDishes.filter { it.category == "Burgers" }.sortedBy { it.priceInr }
        } else emptyList()
    }

    var activeItem by remember(initialItem) { mutableStateOf(initialItem) }
    val variants = remember(activeItem) {
        val parsed = activeItem.parsedVariants()
        if (parsed.isNotEmpty()) parsed else listOf(DishVariant("Regular", 0))
    }
    var selectedVariant by remember(activeItem) { mutableStateOf(variants.first()) }
    var isExploded by remember(initialItem) { mutableStateOf(false) }
    var showStudioPhoto by remember(initialItem) { mutableStateOf(false) }
    var addCheese by remember(activeItem) { mutableStateOf(false) }
    var jainPrep by remember(activeItem) { mutableStateOf(false) }
    var extraChutney by remember(activeItem) { mutableStateOf(false) }
    var spiceLevel by remember(initialItem) { mutableStateOf("Medium") }
    var quantity by remember(initialItem) { mutableIntStateOf(1) }
    var justAdded by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
    }

    LaunchedEffect(justAdded) {
        if (justAdded) {
            delay(420L)
            onDismiss()
        }
    }

    val nameHasCheese = activeItem.name.contains("Cheese", ignoreCase = true) ||
        selectedVariant.label.contains("Cheese", ignoreCase = true)
    val effectiveHasCheese = nameHasCheese || addCheese
    val effectiveHasVeggies = activeItem.category != "Burgers" ||
        activeItem.name.contains("Veg", ignoreCase = true)

    val unitPrice = activeItem.priceInr.toInt() +
        selectedVariant.priceDeltaInr +
        (if (addCheese && !activeItem.name.contains("Cheese", ignoreCase = true)) 20 else 0) +
        (if (extraChutney) 10 else 0)
    val totalPrice = unitPrice * quantity

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = entered,
            enter = fadeIn(tween(300)) + scaleIn(tween(450, easing = FastOutSlowInEasing), initialScale = 0.94f),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Studio Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = copy.studioTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = activeItem.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("studio_close_button"),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close Food Studio", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    // Scrollable Body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Interactive Mode Switcher: Interactive Build ↔ Studio Photo
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StudioPillTab(
                                    selected = !showStudioPhoto,
                                    label = copy.studioTabLabel,
                                    icon = Icons.Rounded.AutoAwesome,
                                    onClick = { showStudioPhoto = false },
                                    modifier = Modifier.weight(1f).testTag("studio_tab_build"),
                                )
                                StudioPillTab(
                                    selected = showStudioPhoto,
                                    label = copy.photoTabLabel,
                                    icon = Icons.Rounded.PhotoCamera,
                                    onClick = { showStudioPhoto = true },
                                    modifier = Modifier.weight(1f).testTag("studio_tab_photo"),
                                )
                            }
                        }

                        // Stage: Photo or Live 14-Category Construction Canvas
                        AnimatedContent(
                            targetState = showStudioPhoto,
                            transitionSpec = {
                                fadeIn(tween(260)) togetherWith fadeOut(tween(200))
                            },
                            label = "studio_stage",
                        ) { photoMode ->
                            if (photoMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(24.dp))
                                ) {
                                    DishThumbnail(
                                        imageGroup = activeItem.parsedImageGroup(),
                                        category = activeItem.category,
                                        contentDescription = activeItem.name,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, ForestPrimary.copy(alpha = 0.72f))
                                                )
                                            )
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        VegJainIndicators(activeItem.jainAvailable)
                                        Surface(color = SageAccent, shape = RoundedCornerShape(999.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.dp), tint = ForestPrimary)
                                                Text("${activeItem.prepMinutes} min", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ForestPrimary)
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    DishConstructionPreview(
                                        category = activeItem.category,
                                        isExploded = isExploded,
                                        hasCheese = effectiveHasCheese,
                                        hasVeggies = effectiveHasVeggies,
                                        hasChutney = extraChutney || activeItem.category in listOf("Vadapav & Dabeli", "Chaat", "Sandwiches"),
                                        jainPrep = jainPrep,
                                        canvasHeight = 220.dp,
                                        showCaptionHeader = false,
                                    )
                                    // Assembled ↔ Ingredient view toggle
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { isExploded = false }
                                                .testTag("studio_mode_assembled"),
                                            color = if (!isExploded) ForestPrimary else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, if (!isExploded) ForestPrimary else MaterialTheme.colorScheme.outlineVariant),
                                            shape = RoundedCornerShape(14.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = copy.modeAssembled,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (!isExploded) Color.White else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { isExploded = true }
                                                .testTag("studio_mode_ingredients"),
                                            color = if (isExploded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, if (isExploded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                            shape = RoundedCornerShape(14.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = copy.modeIngredients,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isExploded) Color.White else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = activeItem.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        // Actual 4-Burger Variant Selector inside Food Studio!
                        if (burgerSiblings.size > 1) {
                            Text(copy.chooseBurgerTitle, style = MaterialTheme.typography.titleMedium)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                burgerSiblings.forEach { burger ->
                                    val selected = burger.id == activeItem.id
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { activeItem = burger }
                                            .testTag("studio_burger_variant_${burger.id}"),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                        else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = burger.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            )
                                            Text(
                                                text = "₹${burger.priceInr}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (variants.size > 1) {
                            Text(copy.chooseVariantTitle, style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                variants.forEach { variant ->
                                    FilterChip(
                                        selected = selectedVariant == variant,
                                        onClick = { selectedVariant = variant },
                                        label = {
                                            val delta = if (variant.priceDeltaInr > 0) " (+₹${variant.priceDeltaInr})" else ""
                                            Text("${variant.label}$delta")
                                        },
                                    )
                                }
                            }
                        }

                        Text(copy.spiceLevelLabel, style = MaterialTheme.typography.titleSmall)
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
                        Text(copy.addOnsLabel, style = MaterialTheme.typography.titleSmall)

                        if (!activeItem.name.contains("Cheese", ignoreCase = true)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(copy.extraCheeseLabel, style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = addCheese, onCheckedChange = { addCheese = it })
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(copy.extraChutneyLabel, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = extraChutney, onCheckedChange = { extraChutney = it })
                        }
                        if (activeItem.jainAvailable) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(copy.jainPrepLabel, style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = jainPrep, onCheckedChange = { jainPrep = it })
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // Sticky Bottom Action Bar with 180ms animated price counter & Add pulse
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            QuantityStepper(
                                quantity = quantity,
                                onDecrement = { if (quantity > 1) quantity-- },
                                onIncrement = { if (quantity < 20) quantity++ },
                            )
                            Button(
                                onClick = {
                                    if (!justAdded) {
                                        onAddConfirmed(
                                            activeItem,
                                            selectedVariant.label,
                                            selectedVariant.priceDeltaInr,
                                            addCheese && !activeItem.name.contains("Cheese", ignoreCase = true),
                                            jainPrep,
                                            extraChutney,
                                            spiceLevel,
                                            quantity,
                                        )
                                        justAdded = true
                                    }
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (justAdded) StatusConfirmed else MaterialTheme.colorScheme.primary,
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("confirm_add_dish_button"),
                            ) {
                                AnimatedContent(
                                    targetState = justAdded to totalPrice,
                                    transitionSpec = {
                                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith fadeOut(tween(120))
                                    },
                                    label = "studio_price_anim",
                                ) { (added, price) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            if (added) Icons.Rounded.CheckCircle else Icons.Rounded.ShoppingBag,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (added) copy.addedToCartLabel else "${copy.addToCartLabel} · ₹$price",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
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
private fun StudioPillTab(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
