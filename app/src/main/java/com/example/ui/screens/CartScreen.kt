package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CartItem
import com.example.model.ClokartPromotions
import com.example.ui.components.ProductVisualArtwork
import com.example.ui.components.formatInr
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CartScreen(
    cartState: UiState<List<CartItem>>,
    productImagesById: Map<String, String> = emptyMap(),
    appliedCouponCode: String = "",
    onUpdateQuantity: (String, Long) -> Unit,
    onRemoveItem: (String) -> Unit,
    onApplyCoupon: (String, Double) -> Unit = { _, _ -> },
    onClearCoupon: () -> Unit = {},
    onProceedToCheckout: () -> Unit,
    onExploreCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (cartState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = cartState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val items = cartState.data
            if (items.isEmpty()) {
                Box(
                    modifier = modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(84.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Your Trivokart Cart is Empty", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Browse our 10 categories and add your favorite items to start shopping.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onExploreCatalog,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("cart_browse_button")
                        ) {
                            Text("Explore Categories")
                        }
                    }
                }
                return
            }

            val subtotal = items.sumOf { it.priceInr * it.quantity }
            val pricing = ClokartPromotions.calculatePricing(subtotal, appliedCouponCode)
            val deliveryFee = pricing.deliveryFeeInr
            val total = pricing.totalInr
            val totalCount = items.sumOf { it.quantity }
            var couponInput by remember(appliedCouponCode) { mutableStateOf(appliedCouponCode) }

            Column(modifier = modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "Shopping Cart ($totalCount items)",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }

                    // Free delivery progress indicator
                    item {
                        val progress = if (deliveryFee == 0.0) 1f else (subtotal / ClokartPromotions.FREE_DELIVERY_THRESHOLD).toFloat().coerceIn(0f, 1f)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (deliveryFee == 0.0) MintContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalShipping,
                                        contentDescription = null,
                                        tint = if (deliveryFee == 0.0) MintSuccess else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            pricing.appliedCouponCode == "FREESHIP" -> "FREESHIP coupon unlocked FREE delivery!"
                                            deliveryFee == 0.0 -> "Yay! You unlocked FREE delivery on this order."
                                            else -> "Add ${formatInr(ClokartPromotions.FREE_DELIVERY_THRESHOLD - subtotal)} more for FREE delivery"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (deliveryFee == 0.0) MintSuccess else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }

                    items(items, key = { it.id }) { item ->
                        CartItemRow(
                            item = item,
                            imageBase64 = productImagesById[item.productId].orEmpty(),
                            onIncrement = { onUpdateQuantity(item.id, item.quantity + 1) },
                            onDecrement = { onUpdateQuantity(item.id, item.quantity - 1) },
                            onDelete = { onRemoveItem(item.id) }
                        )
                    }

                    // Promo Coupons Card
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalOffer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Promo Coupons & Savings", style = MaterialTheme.typography.titleMedium)
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ClokartPromotions.coupons.forEach { coupon ->
                                        val isActive = pricing.appliedCouponCode == coupon.code
                                        FilterChip(
                                            selected = isActive,
                                            onClick = {
                                                if (isActive) {
                                                    onClearCoupon()
                                                } else {
                                                    couponInput = coupon.code
                                                    onApplyCoupon(coupon.code, subtotal)
                                                }
                                            },
                                            label = { Text("${coupon.code} • ${coupon.title}") },
                                            modifier = Modifier.testTag("cart_coupon_chip_${coupon.code}")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = couponInput,
                                        onValueChange = { couponInput = it.uppercase() },
                                        label = { Text("Coupon or Referral code") },
                                        placeholder = { Text("e.g. TRIVO10 or friend's TRV code") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("cart_coupon_input")
                                    )
                                    Button(
                                        onClick = { onApplyCoupon(couponInput, subtotal) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(52.dp).testTag("cart_apply_coupon_button")
                                    ) {
                                        Text("Apply")
                                    }
                                }

                                if (pricing.appliedCouponCode.isNotBlank()) {
                                    Surface(
                                        color = MintContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MintSuccess,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = pricing.couponMessage,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MintSuccess
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    couponInput = ""
                                                    onClearCoupon()
                                                },
                                                modifier = Modifier.testTag("cart_remove_coupon_button")
                                            ) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                } else if (appliedCouponCode.isNotBlank() && pricing.couponMessage.isNotBlank()) {
                                    Text(
                                        text = pricing.couponMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }

                    // Complete Price Breakdown
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Price Details", style = MaterialTheme.typography.titleMedium)
                                PriceLine("Items Subtotal ($totalCount)", formatInr(subtotal))
                                PriceLine(
                                    "Delivery Fee",
                                    if (deliveryFee == 0.0) "FREE" else formatInr(deliveryFee)
                                )
                                if (pricing.discountInr > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Coupon Discount (${pricing.appliedCouponCode})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MintSuccess
                                        )
                                        Text(
                                            text = "- ${formatInr(pricing.discountInr)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MintSuccess
                                        )
                                    }
                                }
                                PriceLine("Payment Modes", "Online UPI/Card or Cash on Delivery")
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Total Payable",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        formatInr(total),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = formatInr(total),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (pricing.discountInr > 0.0) {
                                    "You save ${formatInr(pricing.discountInr)} with ${pricing.appliedCouponCode}"
                                } else {
                                    "Total for $totalCount items"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pricing.discountInr > 0.0) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onProceedToCheckout,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("proceed_to_checkout_button")
                        ) {
                            Icon(Icons.Rounded.ShoppingCartCheckout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Checkout")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    imageBase64: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductVisualArtwork(
                categoryId = item.categoryId,
                imageBase64 = imageBase64,
                modifier = Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)),
                iconSizeDp = 30
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOf(item.selectedSize, item.selectedColor, item.selectedDesign)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatInr(item.priceInr * item.quantity),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDecrement, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                        }
                        Text(
                            text = item.quantity.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(onClick = onIncrement, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove item",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
