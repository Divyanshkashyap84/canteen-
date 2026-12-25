package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.BreakSlot
import com.example.data.CartEntry
import com.example.data.ImageGroup
import com.example.data.LocalizedCopy
import com.example.data.MenuItem
import com.example.data.MerchantSettings
import com.example.ui.components.AnimatedHeartButton
import com.example.ui.components.DishThumbnail
import com.example.ui.components.FoodStudioDialog
import com.example.ui.components.VegJainIndicators
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.SageAccent
import com.example.ui.theme.StatusConfirmed

private data class HomeCategoryTile(
    val label: String,
    val categoryFilter: String,
    val imageGroup: ImageGroup,
)

private val FEATURED_CATEGORIES = listOf(
    HomeCategoryTile("Vadapav", "Vadapav & Dabeli", ImageGroup.SNACKS),
    HomeCategoryTile("Sandwich", "Sandwiches", ImageGroup.HERO),
    HomeCategoryTile("Maggi", "Maggi", ImageGroup.MEALS),
    HomeCategoryTile("Burger", "Burgers", ImageGroup.SNACKS),
    HomeCategoryTile("Chaat", "Chaat", ImageGroup.SNACKS),
    HomeCategoryTile("Chinese", "Chinese", ImageGroup.MEALS),
    HomeCategoryTile("Paratha", "Paratha", ImageGroup.MEALS),
    HomeCategoryTile("Momos", "Momos", ImageGroup.SNACKS),
    HomeCategoryTile("Fries", "French Fries", ImageGroup.SNACKS),
    HomeCategoryTile("Puff", "Puff", ImageGroup.SNACKS),
    HomeCategoryTile("Pulav", "Pulav", ImageGroup.MEALS),
    HomeCategoryTile("Maska Bun", "Maska Bun", ImageGroup.BEVERAGES),
    HomeCategoryTile("Beverages", "Beverages", ImageGroup.BEVERAGES),
    HomeCategoryTile("Breakfast", "Breakfast & Snacks", ImageGroup.SNACKS),
)

@Composable
fun StudentHomeScreen(
    dishes: List<MenuItem>,
    slots: List<BreakSlot>,
    settings: MerchantSettings,
    savedDishIds: Set<String>,
    cart: List<CartEntry>,
    selectedDepartment: String,
    selectedLanguage: AppLanguage,
    copy: LocalizedCopy,
    onLanguageChange: (AppLanguage) -> Unit,
    onSelectCategoryAndOpenMenu: (String) -> Unit,
    onSearchTap: () -> Unit,
    onQuickAdd: (MenuItem) -> Unit,
    onCustomAdd: (MenuItem, String, Int, Boolean, Boolean, Boolean, String, Int) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenCart: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var studioDish by remember { mutableStateOf<MenuItem?>(null) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
    }

    val nextSlot = remember(slots, selectedDepartment) {
        slots.firstOrNull { it.bookable() && (it.department == selectedDepartment || it.department == "All Departments") }
            ?: slots.firstOrNull { it.bookable() }
    }

    // Highlight iconic menu picks first (Vadapav, Veg Cheese Maggi, Cheese Veg Aloo Tikki Burger, etc.)
    val featuredDishes = remember(dishes) {
        val priorityIds = listOf("vd_01", "mg_06", "bg_04", "sw_11", "ch_01", "cn_01", "mm_01", "bv_01")
        val byId = dishes.associateBy { it.id }
        val picked = priorityIds.mapNotNull { byId[it] }.filter { it.available }
        val rest = dishes.filter { it.bestseller && it.available && it.id !in priorityIds }
        (picked + rest).take(8)
    }

    val cartTotal = remember(cart) { cart.sumOf { it.lineTotalInr } }
    val cartCount = remember(cart) { cart.sumOf { it.quantity } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = if (cartCount > 0) 98.dp else 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 01. Editorial Scan-to-Order First Impression (350ms entrance)
            item(key = "home_scan_hero") {
                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(350)) + slideInVertically(tween(350, easing = FastOutSlowInEasing)) { 18 },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Brand micro-eyebrow + Language Switcher (EN / ગુ / હિં)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = copy.campusEyebrow,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = copy.brandTagline,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = copy.cafeSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    AppLanguage.entries.forEach { lang ->
                                        val active = lang == selectedLanguage
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { onLanguageChange(lang) }
                                                .testTag("lang_chip_${lang.code}"),
                                            color = if (active) ForestPrimary else Color.Transparent,
                                            shape = RoundedCornerShape(999.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = lang.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Cinematic Editorial Banner Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9.2f)
                                .clip(RoundedCornerShape(26.dp))
                                .clickable(onClick = onOpenMenu),
                        ) {
                            DishThumbnail(
                                imageGroup = ImageGroup.SNACKS,
                                category = "Burgers",
                                contentDescription = "Smart Canteen studio dish showcase",
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                ForestPrimary.copy(alpha = 0.92f),
                                                ForestPrimary.copy(alpha = 0.45f),
                                                ForestPrimary.copy(alpha = 0.12f),
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = copy.heroEyebrow,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SageAccent,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = copy.heroHeadline,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Color.White,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = settings.openingHours,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        )
                                    }
                                    Surface(
                                        color = SageAccent,
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(StatusConfirmed)
                                            )
                                            Text(
                                                text = copy.preOrderAvailable,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ForestPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Instant Search Pill -> jumps directly into Menu Search
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onSearchTap)
                                .testTag("home_search_bar"),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = copy.searchPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    Icons.Rounded.ArrowForward,
                                    contentDescription = copy.searchPlaceholder,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 02. All 14 Visual Categories (Vadapav, Sandwich, Maggi, Burger front-and-center!)
            item(key = "home_visual_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(copy.popularCategories, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = copy.allCategoriesAction,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenMenu)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(FEATURED_CATEGORIES, key = { it.label }) { cat ->
                            Card(
                                modifier = Modifier
                                    .width(114.dp)
                                    .clickable { onSelectCategoryAndOpenMenu(cat.categoryFilter) }
                                    .testTag("home_cat_${cat.label.lowercase().replace(" ", "_")}"),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column {
                                    DishThumbnail(
                                        imageGroup = cat.imageGroup,
                                        category = cat.categoryFilter,
                                        contentDescription = cat.label,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(78.dp)
                                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                                    )
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Next Pickup Slot Pill Card
            item(key = "next_pickup_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenMenu)
                        .testTag("home_next_pickup_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestPrimary),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = SageAccent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = SageAccent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "${copy.yourNextPickup} · $selectedDepartment",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SageAccent,
                                )
                                Text(
                                    text = nextSlot?.windowText ?: settings.openingHours,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                nextSlot?.let {
                                    Text(
                                        text = "${it.label} · ${it.orderLimitLabel()} pre-orders",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                    )
                                }
                            }
                        }
                        Icon(
                            Icons.Rounded.ArrowForward,
                            contentDescription = copy.exploreMenu,
                            tint = SageAccent,
                        )
                    }
                }
            }

            // 03. Explore the Menu (Tap any dish → Full-Screen Food Studio!)
            item(key = "explore_menu_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(copy.exploreMenu, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${dishes.size} dishes live",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = copy.openStudioHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            items(featuredDishes, key = { "home_dish_${it.id}" }) { dish ->
                val isSaved = dish.id in savedDishIds
                val displayPrice = if (dish.id == "vd_01") dish.priceInr + 5 else dish.priceInr
                val displayName = if (dish.id == "vd_01") "Butter Vadapav" else dish.name

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { studioDish = dish }
                        .testTag("home_dish_card_${dish.id}"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            DishThumbnail(
                                imageGroup = dish.parsedImageGroup(),
                                category = dish.category,
                                contentDescription = displayName,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            VegJainIndicators(dish.jainAvailable)
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${dish.category} · ₹$displayPrice",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedHeartButton(
                                saved = isSaved,
                                dishName = displayName,
                                onToggle = { onToggleSave(dish.id) },
                            )
                            Button(
                                onClick = {
                                    if (dish.id == "vd_01") {
                                        onCustomAdd(dish, "Butter", 5, false, false, false, "Medium", 1)
                                    } else {
                                        onQuickAdd(dish)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_add_${dish.id}"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item(key = "browse_full_menu_cta") {
                Button(
                    onClick = onOpenMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("home_browse_all_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary),
                ) {
                    Icon(Icons.Rounded.RestaurantMenu, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(copy.browseFullMenuCta)
                }
            }
        }

        // Floating Cart Summary Bar with 180ms animated price update
        AnimatedVisibility(
            visible = cartCount > 0,
            enter = fadeIn(tween(240)) + slideInVertically(tween(280)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenCart)
                    .testTag("home_sticky_cart_bar"),
                color = ForestPrimary,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = SageAccent)
                        AnimatedContent(
                            targetState = cartCount to cartTotal,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 }) togetherWith fadeOut(tween(120))
                            },
                            label = "home_cart_price_anim",
                        ) { (count, total) ->
                            Text(
                                text = "${copy.viewCart} · $count ${if (count == 1) "item" else "items"} · ₹$total",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = copy.viewCart, tint = SageAccent)
                }
            }
        }
    }

    studioDish?.let { dish ->
        FoodStudioDialog(
            initialItem = dish,
            allDishes = dishes,
            copy = copy,
            onDismiss = { studioDish = null },
            onAddConfirmed = { item, variant, delta, cheese, jain, chutney, spice, qty ->
                onCustomAdd(item, variant, delta, cheese, jain, chutney, spice, qty)
            },
        )
    }
}
