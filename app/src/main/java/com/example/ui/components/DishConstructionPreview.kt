package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sin

/**
 * 14 distinct real-time dish construction experiences (one signature choreography per category)
 * supporting interactive Assembled (600ms) ↔ Ingredient View (650ms) separation and live
 * layer reactivity when Cheese (250ms), Veggies, Chutney, or Jain options are toggled.
 */
fun constructionCaptionFor(category: String): String = when (category) {
    "Vadapav & Dabeli" -> "Bun opens · spiced filling & butter/cheese added · bun closes"
    "Chaat" -> "Puffed rice, crisp sev, veggies & chutneys combine in the bowl"
    "Chinese" -> "Wok-style ingredient toss, garlic-soy sauce & fresh plating"
    "Burgers" -> "Exploded toasted bun, crispy aloo tikki, veggies & melted cheese"
    "Breakfast & Snacks" -> "Golden flaky crust opens to reveal spiced filling & chutney"
    "Pulav" -> "Fragrant basmati rice, garden veggies & paneer cubes layer together"
    "Paratha" -> "Whole-wheat dough, savory filling, fold & golden griddle sear"
    "Beverages" -> "Warm aromatic liquid pouring with rising steam ribbons"
    "Maska Bun" -> "Soft bakery bun splits open · whipped butter or spread glides on"
    "Maggi" -> "Piping noodles swirl with masala seasoning & melted cheese"
    "Puff" -> "Flaky puff-pastry layers open around the spiced masala core"
    "French Fries" -> "Crispy golden fries & seasoning cascade into the serving carton"
    "Momos" -> "Pleated dumplings reveal spiced filling beside fiery red dip"
    else -> "Bread, layered fillings & cheese stack to a golden toasted grill"
}

private fun ingredientTagsFor(
    category: String,
    hasCheese: Boolean,
    hasVeggies: Boolean,
    hasChutney: Boolean,
    jainPrep: Boolean,
): List<String> = buildList {
    when (category) {
        "Burgers" -> {
            add("Sesame Bun")
            add("Aloo Tikki")
            if (hasVeggies) add("Fresh Veggies")
            if (hasCheese) add("Melted Cheese")
            if (hasChutney) add("Mint Chutney")
        }
        "Vadapav & Dabeli" -> {
            add("Soft Pav")
            add("Spiced Filling")
            add("Peanuts & Sev")
            if (hasCheese) add("Cheese Layer")
            if (hasChutney) add("Garlic/Mint")
        }
        "Chaat" -> {
            add("Crisp Puris / Bhel")
            add("Nylon Sev")
            if (hasVeggies) add("Curd & Veggies")
            add("Sweet & Green Chutney")
            if (hasCheese) add("Grated Cheese")
        }
        "Chinese" -> {
            add("Wok Noodles / Rice")
            add("Garlic Soy Glaze")
            if (hasVeggies) add("Spring Peppers")
            add("Smoky Toss")
        }
        "Paratha" -> {
            add("Wheat Dough")
            add("Stuffed Core")
            add("Tawa Butter")
            if (hasCheese) add("Cheese Stuffing")
        }
        "Sandwiches" -> {
            add("Grilled Bread")
            if (hasVeggies) add("Crisp Veggies")
            add("Green Chutney")
            if (hasCheese) add("Melted Cheese")
        }
        "Maggi" -> {
            add("Classic Noodles")
            add("Masala Magic")
            if (hasVeggies) add("Garden Corn & Peas")
            if (hasCheese) add("Cheese Melt")
        }
        "Puff" -> {
            add("Flaky Pastry")
            add("Masala Aloo Core")
            if (hasCheese) add("Cheese Fill")
            if (hasChutney) add("Tangy Chutney")
        }
        "French Fries" -> {
            add("Golden Fries")
            add("Seasoning Dust")
            if (hasCheese) add("Cheese Drizzle")
        }
        "Momos" -> {
            add("Pleated Wrapper")
            add("Spiced Veg Fill")
            add("Red Garlic Dip")
        }
        "Pulav" -> {
            add("Basmati Rice")
            add("Garden Veggies")
            add("Ghee & Spices")
        }
        "Maska Bun" -> {
            add("Warm Bakery Bun")
            add("Whipped Maska")
            if (hasCheese) add("Extra Rich Spread")
        }
        "Beverages" -> {
            add("Fresh Brew")
            add("Hot Milk Foam")
            add("Cardamom Aroma")
        }
        else -> {
            add("Crispy Crust")
            add("Spiced Filling")
            add("Tangy Chutney")
        }
    }
    if (jainPrep) add("Jain · No Onion/Garlic")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DishConstructionPreview(
    category: String,
    modifier: Modifier = Modifier,
    isExploded: Boolean = false,
    hasCheese: Boolean = false,
    hasVeggies: Boolean = true,
    hasChutney: Boolean = false,
    jainPrep: Boolean = false,
    canvasHeight: Dp = 190.dp,
    showCaptionHeader: Boolean = true,
) {
    // 650ms explode separation, 600ms smooth assemble stack
    val explodeFactor by animateFloatAsState(
        targetValue = if (isExploded) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isExploded) 650 else 600,
            easing = FastOutSlowInEasing,
        ),
        label = "studio_explode",
    )
    // 250ms cheese layer pop when cheese variant/add-on toggled
    val cheeseAlpha by animateFloatAsState(
        targetValue = if (hasCheese) 1f else 0f,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "cheese_layer",
    )
    // 250ms veggie layer pop when veggie burger/topping selected
    val veggieAlpha by animateFloatAsState(
        targetValue = if (hasVeggies) 1f else 0f,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "veggie_layer",
    )
    // Ambient breathing motion for steam, wok toss, floating particles
    val ambient = rememberInfiniteTransition(label = "dish_ambient")
    val pulse by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ambient_pulse",
    )

    val sageBg = Color(0xFFDDE7C9)
    val forestInk = Color(0xFF172C23)
    val orangeAccent = Color(0xFFE76B35)
    val cheeseGold = Color(0xFFF5C43D)
    val bunTan = Color(0xFFD4924A)
    val bunDark = Color(0xFF9E6126)
    val pattyBrown = Color(0xFF8A471E)
    val mintGreen = Color(0xFF3E9448)
    val tomatoRed = Color(0xFFD94A38)
    val cream = Color(0xFFFFFBF2)

    val ingredientTags = ingredientTagsFor(category, hasCheese, hasVeggies, hasChutney, jainPrep)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        sageBg.copy(alpha = 0.68f),
                        Color(0xFFF4EFE4),
                    )
                )
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showCaptionHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isExploded) "Ingredient Layers" else "Assembled Build",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = forestInk,
                )
                Surface(
                    color = forestInk,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.bodySmall,
                        color = cream,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.radialGradient(
                        listOf(Color.White, Color(0xFFF6F1E6))
                    )
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f + 12f
                val scale = (size.height / 190.dp.toPx()).coerceIn(0.62f, 1.35f)
                val sep = explodeFactor * 32f * scale
                val breath = (pulse - 0.5f) * 5f * scale

                // Soft ceramic plate shadow
                drawOval(
                    color = Color(0x18172C23),
                    topLeft = Offset(cx - 108f * scale, cy + 38f * scale),
                    size = Size(216f * scale, 22f * scale),
                )

                when (category) {
                    "Burgers" -> {
                        val plateY = cy + 36f * scale
                        drawRoundRect(
                            color = Color(0xFFEAE3D5),
                            topLeft = Offset(cx - 100f * scale, plateY),
                            size = Size(200f * scale, 12f * scale),
                            cornerRadius = CornerRadius(6f * scale, 6f * scale),
                        )
                        // Bottom bun
                        drawRoundRect(
                            color = bunTan,
                            topLeft = Offset(cx - 66f * scale, cy + 12f * scale + sep * 0.45f),
                            size = Size(132f * scale, 22f * scale),
                            cornerRadius = CornerRadius(10f * scale, 10f * scale),
                        )
                        // Crisp Aloo Tikki patty
                        drawRoundRect(
                            color = pattyBrown,
                            topLeft = Offset(cx - 60f * scale, cy - 10f * scale + sep * 0.05f + breath * 0.3f),
                            size = Size(120f * scale, 21f * scale),
                            cornerRadius = CornerRadius(10f * scale, 10f * scale),
                        )
                        // Crispy crust speckles on patty
                        for (k in -3..3) {
                            drawCircle(
                                color = Color(0xFFC47A3C),
                                radius = 2.6f * scale,
                                center = Offset(cx + k * 14f * scale, cy + sep * 0.05f + breath * 0.3f),
                            )
                        }
                        // Fresh Veggies layer (lettuce + tomato slices)
                        if (veggieAlpha > 0.01f) {
                            drawRoundRect(
                                color = mintGreen.copy(alpha = veggieAlpha),
                                topLeft = Offset(cx - 64f * scale, cy - 22f * scale - sep * 0.45f + breath * 0.5f),
                                size = Size(128f * scale, 10f * scale),
                                cornerRadius = CornerRadius(5f * scale, 5f * scale),
                            )
                            drawRoundRect(
                                color = tomatoRed.copy(alpha = veggieAlpha),
                                topLeft = Offset(cx - 52f * scale, cy - 30f * scale - sep * 0.65f + breath * 0.5f),
                                size = Size(48f * scale, 8f * scale),
                                cornerRadius = CornerRadius(4f * scale, 4f * scale),
                            )
                            drawRoundRect(
                                color = tomatoRed.copy(alpha = veggieAlpha),
                                topLeft = Offset(cx + 4f * scale, cy - 30f * scale - sep * 0.65f + breath * 0.5f),
                                size = Size(48f * scale, 8f * scale),
                                cornerRadius = CornerRadius(4f * scale, 4f * scale),
                            )
                        }
                        // Melted Cheese slice (pops in 250ms!)
                        if (cheeseAlpha > 0.01f) {
                            val cheeseY = cy - (if (veggieAlpha > 0.2f) 38f else 22f) * scale - sep * 0.95f
                            val cheesePath = Path().apply {
                                moveTo(cx - 62f * scale, cheeseY)
                                lineTo(cx + 62f * scale, cheeseY)
                                lineTo(cx + 58f * scale, cheeseY + 12f * scale)
                                lineTo(cx + 34f * scale, cheeseY + 20f * scale)
                                lineTo(cx + 12f * scale, cheeseY + 10f * scale)
                                lineTo(cx - 18f * scale, cheeseY + 19f * scale)
                                lineTo(cx - 48f * scale, cheeseY + 10f * scale)
                                lineTo(cx - 60f * scale, cheeseY + 14f * scale)
                                close()
                            }
                            drawPath(cheesePath, color = cheeseGold.copy(alpha = cheeseAlpha))
                        }
                        // Extra mint chutney drizzle
                        if (hasChutney) {
                            drawRoundRect(
                                color = Color(0xFF2B7A3B),
                                topLeft = Offset(cx - 44f * scale, cy - 42f * scale - sep * 1.15f),
                                size = Size(88f * scale, 5f * scale),
                                cornerRadius = CornerRadius(3f * scale, 3f * scale),
                            )
                        }
                        // Top sesame brioche bun
                        val topBunY = cy - (if (cheeseAlpha > 0.2f) 66f else 52f) * scale - sep * 1.35f + breath
                        drawRoundRect(
                            color = bunTan,
                            topLeft = Offset(cx - 66f * scale, topBunY),
                            size = Size(132f * scale, 32f * scale),
                            cornerRadius = CornerRadius(32f * scale, 32f * scale),
                        )
                        // Sesame seeds
                        for (s in listOf(-36f, -18f, 0f, 18f, 36f, -26f, 10f, 28f)) {
                            val sy = if (s in listOf(-26f, 10f, 28f)) 16f else 9f
                            drawOval(
                                color = cream.copy(alpha = 0.9f),
                                topLeft = Offset(cx + s * scale - 3f * scale, topBunY + sy * scale),
                                size = Size(6f * scale, 3.4f * scale),
                            )
                        }
                    }

                    "Vadapav & Dabeli", "Maska Bun" -> {
                        val isMaska = category == "Maska Bun"
                        drawRoundRect(Color(0xFFEAE3D5), Offset(cx - 96f * scale, cy + 34f * scale), Size(192f * scale, 12f * scale), CornerRadius(6f * scale, 6f * scale))
                        // Bottom pav
                        drawRoundRect(bunTan, Offset(cx - 64f * scale, cy + 8f * scale + sep * 0.4f), Size(128f * scale, 24f * scale), CornerRadius(10f * scale, 10f * scale))
                        // Vada / Dabeli masala / Whipped butter
                        if (isMaska) {
                            drawRoundRect(
                                color = if (hasCheese) cheeseGold else Color(0xFFFDF3C6),
                                topLeft = Offset(cx - 56f * scale, cy - 8f * scale - sep * 0.1f),
                                size = Size(112f * scale, 16f * scale),
                                cornerRadius = CornerRadius(8f * scale, 8f * scale),
                            )
                        } else {
                            drawOval(
                                color = if (category == "Vadapav & Dabeli") Color(0xFFC97828) else pattyBrown,
                                topLeft = Offset(cx - 50f * scale, cy - 16f * scale - sep * 0.1f + breath * 0.3f),
                                size = Size(100f * scale, 30f * scale),
                            )
                        }
                        if (hasChutney) {
                            drawRoundRect(mintGreen, Offset(cx - 52f * scale, cy - 22f * scale - sep * 0.5f), Size(104f * scale, 7f * scale), CornerRadius(4f * scale, 4f * scale))
                        }
                        if (cheeseAlpha > 0.01f) {
                            drawRoundRect(cheeseGold.copy(alpha = cheeseAlpha), Offset(cx - 50f * scale, cy - 28f * scale - sep * 0.85f), Size(100f * scale, 9f * scale), CornerRadius(4f * scale, 4f * scale))
                        }
                        // Top pav opening upward smoothly
                        drawRoundRect(bunTan, Offset(cx - 64f * scale, cy - 52f * scale - sep * 1.15f + breath), Size(128f * scale, 30f * scale), CornerRadius(16f * scale, 16f * scale))
                    }

                    "Sandwiches" -> {
                        drawRoundRect(Color(0xFFEAE3D5), Offset(cx - 98f * scale, cy + 34f * scale), Size(196f * scale, 12f * scale), CornerRadius(6f * scale, 6f * scale))
                        drawRoundRect(bunTan, Offset(cx - 72f * scale, cy + 12f * scale + sep * 0.3f), Size(144f * scale, 18f * scale), CornerRadius(6f * scale, 6f * scale))
                        drawRoundRect(mintGreen, Offset(cx - 64f * scale, cy - 2f * scale - sep * 0.15f), Size(128f * scale, 12f * scale), CornerRadius(4f * scale, 4f * scale))
                        if (veggieAlpha > 0.01f) {
                            drawRoundRect(tomatoRed.copy(alpha = veggieAlpha), Offset(cx - 56f * scale, cy - 12f * scale - sep * 0.5f), Size(112f * scale, 9f * scale), CornerRadius(4f * scale, 4f * scale))
                        }
                        if (cheeseAlpha > 0.01f) {
                            drawRoundRect(cheeseGold.copy(alpha = cheeseAlpha), Offset(cx - 62f * scale, cy - 22f * scale - sep * 0.85f), Size(124f * scale, 10f * scale), CornerRadius(4f * scale, 4f * scale))
                        }
                        val topY = cy - 42f * scale - sep * 1.2f + breath * 0.6f
                        drawRoundRect(bunTan, Offset(cx - 72f * scale, topY), Size(144f * scale, 20f * scale), CornerRadius(6f * scale, 6f * scale))
                        for (g in -3..3) {
                            drawLine(
                                color = bunDark,
                                start = Offset(cx + g * 18f * scale, topY + 2f * scale),
                                end = Offset(cx + g * 18f * scale + 8f * scale, topY + 18f * scale),
                                strokeWidth = 3f * scale,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    "Beverages" -> {
                        // Rising aromatic steam ribbons
                        for (i in -1..1) {
                            val sx = cx + i * 22f * scale
                            val wave = sin((pulse * 6.28f) + i * 1.2f) * 8f * scale
                            val path = Path().apply {
                                moveTo(sx, cy - 30f * scale - sep * 0.4f)
                                cubicTo(sx + wave, cy - 48f * scale, sx - wave, cy - 66f * scale, sx + wave * 0.4f, cy - 82f * scale)
                            }
                            drawPath(path, color = orangeAccent.copy(alpha = 0.65f), style = Stroke(3.5f * scale, cap = StrokeCap.Round))
                        }
                        // Pouring stream in Ingredient view
                        if (explodeFactor > 0.05f) {
                            drawLine(
                                color = Color(0xFFB36D39).copy(alpha = explodeFactor),
                                start = Offset(cx, cy - 84f * scale),
                                end = Offset(cx, cy - 10f * scale),
                                strokeWidth = 7f * scale,
                                cap = StrokeCap.Round,
                            )
                        }
                        // Cup body + handle
                        drawRoundRect(forestInk, Offset(cx - 42f * scale, cy - 24f * scale), Size(84f * scale, 58f * scale), CornerRadius(14f * scale, 14f * scale))
                        val liquidH = 38f * scale * (0.55f + 0.45f * pulse)
                        drawRoundRect(Color(0xFFB36D39), Offset(cx - 34f * scale, cy + 28f * scale - liquidH), Size(68f * scale, liquidH), CornerRadius(8f * scale, 8f * scale))
                        drawArc(forestInk, -75f, 150f, false, Offset(cx + 30f * scale, cy - 12f * scale), Size(28f * scale, 32f * scale), style = Stroke(7f * scale))
                    }

                    "Maggi", "Chinese", "Pulav", "Chaat" -> {
                        val baseColor = when (category) {
                            "Maggi" -> cheeseGold
                            "Pulav" -> Color(0xFFF6E8C1)
                            "Chaat" -> orangeAccent
                            else -> Color(0xFFC84D22)
                        }
                        // Ceramic bowl
                        drawArc(
                            color = forestInk,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(cx - 78f * scale, cy - 14f * scale),
                            size = Size(156f * scale, 96f * scale),
                        )
                        // Swirling strands / rice / chaat layers floating upward in Ingredient view
                        for (j in 0..5) {
                            val wobble = sin((pulse * 6.28f) + j * 0.85f) * 6f * scale
                            drawRoundRect(
                                color = baseColor,
                                topLeft = Offset(cx - 60f * scale + j * 18f * scale, cy - 18f * scale - wobble - sep * (0.3f + (j % 3) * 0.25f)),
                                size = Size(30f * scale, 14f * scale),
                                cornerRadius = CornerRadius(7f * scale, 7f * scale),
                            )
                        }
                        if (cheeseAlpha > 0.01f) {
                            drawRoundRect(
                                color = cheeseGold.copy(alpha = cheeseAlpha),
                                topLeft = Offset(cx - 50f * scale, cy - 32f * scale - sep * 0.9f),
                                size = Size(100f * scale, 10f * scale),
                                cornerRadius = CornerRadius(5f * scale, 5f * scale),
                            )
                        }
                        for (d in -3..3) {
                            drawCircle(
                                color = if (d % 2 == 0) mintGreen else tomatoRed,
                                radius = 5.5f * scale,
                                center = Offset(cx + d * 19f * scale, cy - 38f * scale - sep * (0.5f + abs(d) * 0.14f) + breath),
                            )
                        }
                    }

                    "French Fries" -> {
                        for (f in -3..3) {
                            drawRoundRect(
                                color = cheeseGold,
                                topLeft = Offset(cx + f * 15f * scale - 5f * scale, cy - 38f * scale - sep * (0.25f + abs(f) * 0.2f) + breath * 0.4f),
                                size = Size(11f * scale, 64f * scale),
                                cornerRadius = CornerRadius(4f * scale, 4f * scale),
                            )
                        }
                        if (cheeseAlpha > 0.01f) {
                            drawRoundRect(Color(0xFFFFD84D).copy(alpha = cheeseAlpha), Offset(cx - 48f * scale, cy - 28f * scale - sep * 0.8f), Size(96f * scale, 8f * scale), CornerRadius(4f * scale, 4f * scale))
                        }
                        drawRoundRect(orangeAccent, Offset(cx - 56f * scale, cy - 2f * scale), Size(112f * scale, 44f * scale), CornerRadius(10f * scale, 10f * scale))
                    }

                    "Paratha" -> {
                        drawCircle(bunTan, radius = 52f * scale, center = Offset(cx, cy + 4f * scale))
                        drawCircle(bunDark, radius = 38f * scale, center = Offset(cx, cy + 4f * scale), style = Stroke(3.5f * scale))
                        if (cheeseAlpha > 0.01f || explodeFactor > 0.1f) {
                            drawRoundRect(
                                color = cheeseGold,
                                topLeft = Offset(cx - 18f * scale, cy - 12f * scale - sep * 0.7f + breath),
                                size = Size(36f * scale, 20f * scale),
                                cornerRadius = CornerRadius(6f * scale, 6f * scale),
                            )
                        }
                        drawCircle(mintGreen, radius = 13f * scale, center = Offset(cx + 68f * scale, cy + 20f * scale - sep * 0.2f))
                    }

                    else -> {
                        // Puff / Momos / Breakfast & Snacks cross-section & chutney plating
                        drawRoundRect(Color(0xFFEAE3D5), Offset(cx - 98f * scale, cy + 32f * scale), Size(196f * scale, 12f * scale), CornerRadius(6f * scale, 6f * scale))
                        val outerTri = Path().apply {
                            moveTo(cx, cy - 46f * scale - sep * 0.9f + breath)
                            lineTo(cx - 62f * scale, cy + 28f * scale)
                            lineTo(cx + 62f * scale, cy + 28f * scale)
                            close()
                        }
                        drawPath(outerTri, color = bunTan)
                        // Spiced masala core revealed when exploded
                        if (explodeFactor > 0.08f) {
                            drawOval(
                                color = pattyBrown.copy(alpha = explodeFactor),
                                topLeft = Offset(cx - 28f * scale, cy - 6f * scale),
                                size = Size(56f * scale, 28f * scale),
                            )
                        }
                        if (cheeseAlpha > 0.01f) {
                            drawRoundRect(cheeseGold.copy(alpha = cheeseAlpha), Offset(cx - 26f * scale, cy - 16f * scale - sep * 0.4f), Size(52f * scale, 9f * scale), CornerRadius(4f * scale, 4f * scale))
                        }
                        drawCircle(mintGreen, radius = 14f * scale, center = Offset(cx + 76f * scale, cy + 16f * scale))
                        drawCircle(tomatoRed, radius = 12f * scale, center = Offset(cx - 76f * scale, cy + 18f * scale))
                    }
                }
            }
        }

        // Floating Ingredient Chips appear smoothly in Ingredient View
        AnimatedVisibility(
            visible = isExploded,
            enter = fadeIn(tween(250)) + scaleIn(tween(250)),
            exit = fadeOut(tween(180)) + scaleOut(tween(180)),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ingredientTags.forEach { tag ->
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "• $tag",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = forestInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = constructionCaptionFor(category),
            style = MaterialTheme.typography.bodySmall,
            color = forestInk.copy(alpha = 0.78f),
        )
    }
}
