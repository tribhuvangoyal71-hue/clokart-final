package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ClokartCatalog
import com.example.model.Product
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.util.Locale

fun formatInr(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }
    return formatter.format(amount)
}

fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxSide / sampleSize > 960) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val targetMax = 520
        val scale = minOf(
            targetMax.toFloat() / decoded.width.coerceAtLeast(1),
            targetMax.toFloat() / decoded.height.coerceAtLeast(1),
            1f
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it != decoded) decoded.recycle() }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        var quality = 75
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 150_000 && quality > 35) {
            out.reset()
            quality -= 15
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        val bytes = out.toByteArray()
        scaled.recycle()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ProductVisualArtwork(
    categoryId: String,
    imageBase64: String = "",
    modifier: Modifier = Modifier,
    iconSizeDp: Int = 46
) {
    val decodedBitmap = remember(imageBase64) { decodeBase64ToImageBitmap(imageBase64) }
    if (decodedBitmap != null) {
        Image(
            bitmap = decodedBitmap,
            contentDescription = "Product image",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    val cat = remember(categoryId) { ClokartCatalog.categoryById(categoryId) }
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        cat.accentColor.copy(alpha = 0.16f),
                        cat.accentColor.copy(alpha = 0.32f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.9f),
            shadowElevation = 2.dp,
            modifier = Modifier.size((iconSizeDp + 26).dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = cat.icon,
                    contentDescription = cat.title,
                    tint = cat.accentColor,
                    modifier = Modifier.size(iconSizeDp.dp)
                )
            }
        }
    }
}

@Composable
fun ClokartProductCard(
    product: Product,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = remember(product.categoryId) { ClokartCatalog.categoryById(product.categoryId) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "card_press_scale"
    )
    val discountPercent = if (product.originalPriceInr > product.priceInr) {
        (((product.originalPriceInr - product.priceInr) / product.originalPriceInr) * 100).toInt()
    } else 0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("product_card_${product.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                ProductVisualArtwork(
                    categoryId = product.categoryId,
                    imageBase64 = product.imageBase64,
                    modifier = Modifier.fillMaxSize(),
                    iconSizeDp = 42
                )
                if (discountPercent > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "$discountPercent% OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = product.subCategory.ifBlank { category.shortTitle },
                        style = MaterialTheme.typography.labelSmall,
                        color = category.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (product.sizes.isNotEmpty()) "${product.sizes.size} sizes • ${product.colors.size.coerceAtLeast(1)} colors" else "Ready to ship",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = formatInr(product.priceInr),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (product.originalPriceInr > product.priceInr) {
                            Text(
                                text = formatInr(product.originalPriceInr),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onQuickAdd,
                        enabled = product.stockCount > 0,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("quick_add_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddShoppingCart,
                            contentDescription = "Quick add ${product.name} to cart"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorSwatchChip(
    colorName: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val swatchColor = remember(colorName) { guessSwatchColor(colorName) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = colorName,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun guessSwatchColor(name: String): Color {
    val lower = name.lowercase()
    return when {
        "black" in lower || "jet" in lower || "charcoal" in lower -> Color(0xFF1F1F24)
        "white" in lower || "ivory" in lower || "pearl" in lower -> Color(0xFFF3EFE6)
        "blue" in lower || "navy" in lower || "ocean" in lower -> Color(0xFF1E40AF)
        "red" in lower || "crimson" in lower || "coral" in lower -> Color(0xFFE11D48)
        "green" in lower || "emerald" in lower || "olive" in lower || "forest" in lower -> Color(0xFF15803D)
        "gold" in lower || "amber" in lower || "yellow" in lower -> Color(0xFFD97706)
        "pink" in lower || "rose" in lower || "magenta" in lower -> Color(0xFFDB2777)
        "purple" in lower || "violet" in lower -> Color(0xFF7C3AED)
        "brown" in lower || "espresso" in lower || "walnut" in lower || "teak" in lower -> Color(0xFF78350F)
        "silver" in lower || "steel" in lower || "chrome" in lower || "grey" in lower -> Color(0xFF94A3B8)
        else -> Color(0xFF6366F1)
    }
}
