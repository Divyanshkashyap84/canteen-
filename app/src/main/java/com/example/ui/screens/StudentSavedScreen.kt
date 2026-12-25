package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CanteenOrder
import com.example.data.MenuItem
import com.example.ui.components.AnimatedHeartButton
import com.example.ui.components.DishThumbnail
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VegJainIndicators

@Composable
fun StudentSavedScreen(
    dishes: List<MenuItem>,
    savedDishIds: Set<String>,
    recentOrders: List<CanteenOrder>,
    onToggleSave: (String) -> Unit,
    onQuickAdd: (MenuItem) -> Unit,
    onReorder: (CanteenOrder) -> Unit,
    onBrowseMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val savedDishes = remember(dishes, savedDishIds) {
        dishes.filter { it.id in savedDishIds }
    }

    if (savedDishes.isEmpty() && recentOrders.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStatePanel(
                icon = Icons.Rounded.Favorite,
                title = "No saved dishes yet",
                subtitle = "Tap the heart on any campus dish to save your favourites for one-tap break ordering.",
                actionLabel = "Explore Menu",
                onAction = onBrowseMenu,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (recentOrders.isNotEmpty()) {
            item(key = "quick_reorder_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quick Reorder", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentOrders.take(5), key = { "reorder_${it.id}" }) { order ->
                            Card(
                                modifier = Modifier.width(240.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${order.tokenCode} · ₹${order.totalAmountInr}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = order.itemsSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    OutlinedButton(
                                        onClick = { onReorder(order) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("quick_reorder_${order.tokenCode}"),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Reorder")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "saved_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Saved Favourites", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${savedDishes.size} saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (savedDishes.isEmpty()) {
            item(key = "saved_empty_hint") {
                EmptyStatePanel(
                    icon = Icons.Rounded.Favorite,
                    title = "Tap hearts to save dishes",
                    subtitle = "Save Maggi, Puff, Tea, or your go-to Sandwiches for faster break orders.",
                    actionLabel = "Browse Menu",
                    onAction = onBrowseMenu,
                )
            }
        } else {
            items(savedDishes, key = { "saved_item_${it.id}" }) { dish ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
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
                        DishThumbnail(
                            imageGroup = dish.parsedImageGroup(),
                            category = dish.category,
                            contentDescription = dish.name,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            VegJainIndicators(dish.jainAvailable)
                            Text(
                                text = dish.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${dish.category} · ₹${dish.priceInr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedHeartButton(
                                saved = true,
                                dishName = dish.name,
                                onToggle = { onToggleSave(dish.id) },
                            )
                            Button(
                                onClick = { onQuickAdd(dish) },
                                enabled = dish.available,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("saved_add_${dish.id}"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (dish.available) "Add" else "Out")
                            }
                        }
                    }
                }
            }
        }
    }
}
