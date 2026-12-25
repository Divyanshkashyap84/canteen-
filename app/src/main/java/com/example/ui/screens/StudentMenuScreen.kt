package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.CampusDepartments
import com.example.data.CartEntry
import com.example.data.ImageGroup
import com.example.data.LocalizedCopy
import com.example.data.MenuItem
import com.example.data.MenuSeedCatalog
import com.example.data.MerchantSettings
import com.example.ui.components.AnimatedHeartButton
import com.example.ui.components.DishThumbnail
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FoodStudioDialog
import com.example.ui.components.QuantityStepper
import com.example.ui.components.VegJainIndicators
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.JainAmber

@Composable
fun StudentMenuScreen(
    dishes: List<MenuItem>,
    settings: MerchantSettings,
    selectedDepartment: String,
    selectedCategory: String,
    searchQuery: String,
    jainOnly: Boolean,
    savedDishIds: Set<String>,
    cart: List<CartEntry>,
    copy: LocalizedCopy,
    onDepartmentChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleJain: () -> Unit,
    onToggleSave: (String) -> Unit,
    onQuickAdd: (MenuItem) -> Unit,
    onCustomAdd: (MenuItem, String, Int, Boolean, Boolean, Boolean, String, Int) -> Unit,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onOpenCart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var customizingDish by remember { mutableStateOf<MenuItem?>(null) }

    val categories = remember(dishes) {
        val dynamicCats = dishes.map { it.category }.distinct()
        listOf("All") + (MenuSeedCatalog.CATEGORIES.filter { it in dynamicCats } +
            dynamicCats.filterNot { it in MenuSeedCatalog.CATEGORIES })
    }

    val filteredDishes = remember(dishes, selectedCategory, searchQuery, jainOnly) {
        dishes.filter { dish ->
            val catOk = selectedCategory == "All" || dish.category == selectedCategory
            val jainOk = !jainOnly || dish.jainAvailable
            val q = searchQuery.trim().lowercase()
            val searchOk = q.isEmpty() ||
                dish.name.lowercase().contains(q) ||
                dish.category.lowercase().contains(q) ||
                dish.description.lowercase().contains(q)
            catOk && jainOk && searchOk
        }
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
                bottom = if (cartCount > 0) 96.dp else 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Banner
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.2f)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    DishThumbnail(
                        imageGroup = ImageGroup.HERO,
                        category = if (selectedCategory == "All") "Sandwiches" else selectedCategory,
                        contentDescription = "Smart Canteen featured dishes",
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        ForestPrimary.copy(alpha = 0.90f),
                                        ForestPrimary.copy(alpha = 0.35f),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "${dishes.size} dishes · 84 variants · ${categories.size - 1} categories",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Text(
                            text = settings.announcement,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(0.85f),
                        )
                    }
                }
            }

            // Department Quick Strip
            item(key = "dept_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Pickup Department",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CampusDepartments.ALL) { dept ->
                            FilterChip(
                                selected = selectedDepartment == dept,
                                onClick = { onDepartmentChange(dept) },
                                label = { Text(dept) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                            )
                        }
                    }
                }
            }

            // Search + Jain Filter
            item(key = "search_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search dosa, samosa, chai...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_search_input"),
                    )
                    FilterChip(
                        selected = jainOnly,
                        onClick = onToggleJain,
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Eco,
                                contentDescription = null,
                                tint = if (jainOnly) Color.White else JainAmber,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("Jain") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = JainAmber,
                            selectedLabelColor = Color.White,
                        ),
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            // 14 Category Chips
            item(key = "category_chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { onCategoryChange(category) },
                            label = { Text(category) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            item(key = "results_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (selectedCategory == "All") "All Menu Items" else selectedCategory,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${filteredDishes.size} items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (filteredDishes.isEmpty()) {
                item(key = "empty_dishes") {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Search,
                        title = "No matching dishes",
                        subtitle = "Try clearing your search or Jain filter to explore all 77 campus dishes.",
                        actionLabel = "Reset Filters",
                        onAction = {
                            onCategoryChange("All")
                            onSearchChange("")
                            if (jainOnly) onToggleJain()
                        },
                    )
                }
            } else {
                items(filteredDishes, key = { it.id }) { dish ->
                    val defaultEntry = cart.firstOrNull { it.item.id == dish.id }
                    MenuDishCard(
                        item = dish,
                        isSaved = dish.id in savedDishIds,
                        cartEntry = defaultEntry,
                        onToggleSave = { onToggleSave(dish.id) },
                        onOpenCustomize = { customizingDish = dish },
                        onQuickAdd = { onQuickAdd(dish) },
                        onIncrement = { defaultEntry?.let { onIncrement(it.key) } },
                        onDecrement = { defaultEntry?.let { onDecrement(it.key) } },
                    )
                }
            }
        }

        // Floating Cart Summary Bar
        AnimatedVisibility(
            visible = cartCount > 0,
            enter = fadeIn() + slideInVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenCart)
                    .testTag("floating_cart_bar"),
                color = MaterialTheme.colorScheme.secondary,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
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
                        Icon(
                            Icons.Rounded.ShoppingBag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                        )
                        Column {
                            Text(
                                text = "$cartCount ${if (cartCount == 1) "item" else "items"} · ₹$cartTotal",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondary,
                            )
                            Text(
                                text = "Choose slot & prepaid UPI →",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f),
                            )
                        }
                    }
                    Icon(
                        Icons.Rounded.ArrowForward,
                        contentDescription = "Open cart",
                        tint = MaterialTheme.colorScheme.onSecondary,
                    )
                }
            }
        }
    }

    customizingDish?.let { dish ->
        FoodStudioDialog(
            initialItem = dish,
            allDishes = dishes,
            copy = copy,
            onDismiss = { customizingDish = null },
            onAddConfirmed = { item, variant, delta, cheese, jain, chutney, spice, qty ->
                onCustomAdd(item, variant, delta, cheese, jain, chutney, spice, qty)
            },
        )
    }
}

@Composable
private fun MenuDishCard(
    item: MenuItem,
    isSaved: Boolean,
    cartEntry: CartEntry?,
    onToggleSave: () -> Unit,
    onOpenCustomize: () -> Unit,
    onQuickAdd: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.available, onClick = onOpenCustomize)
            .testTag("dish_card_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.available) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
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
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                DishThumbnail(
                    imageGroup = item.parsedImageGroup(),
                    category = item.category,
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item.bestseller) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(bottomEnd = 10.dp),
                        modifier = Modifier.align(Alignment.TopStart),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                "Top",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VegJainIndicators(item.jainAvailable)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                "${item.prepMinutes}m",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    AnimatedHeartButton(
                        saved = isSaved,
                        dishName = item.name,
                        onToggle = onToggleSave,
                        modifier = Modifier.testTag("save_dish_${item.id}"),
                    )
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "₹${item.priceInr}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!item.available) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                "Sold Out",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    } else if (cartEntry != null) {
                        QuantityStepper(
                            quantity = cartEntry.quantity,
                            onDecrement = onDecrement,
                            onIncrement = onIncrement,
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onOpenCustomize,
                                modifier = Modifier.testTag("customize_dish_${item.id}"),
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = "Customize ${item.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Button(
                                onClick = onQuickAdd,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("quick_add_${item.id}"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
