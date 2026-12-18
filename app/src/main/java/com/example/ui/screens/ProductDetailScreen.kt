package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.model.ClokartCatalog
import com.example.model.Product
import com.example.ui.components.ClokartProductCard
import com.example.ui.components.ColorSwatchChip
import com.example.ui.components.ProductVisualArtwork
import com.example.ui.components.formatInr
import com.example.ui.components.shareClokartProduct
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    product: Product?,
    isBusy: Boolean,
    isWishlisted: Boolean = false,
    personalReferralCode: String = "",
    allProducts: List<Product> = emptyList(),
    wishlistIds: Set<String> = emptySet(),
    onBack: () -> Unit,
    onToggleWishlist: () -> Unit = {},
    onAddToCart: (Product, Long, String, String, String) -> Unit,
    onBuyNow: (Product, Long, String, String, String) -> Unit,
    onProductClick: (Product) -> Unit = {},
    onQuickAdd: (Product) -> Unit = {},
    onToggleProductWishlist: (Product) -> Unit = {}
) {
    if (product == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Product Details") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { inner ->
            Box(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentAlignment = Alignment.Center
            ) {
                Text("Product not found or removed by CEO.")
            }
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val category = remember(product.categoryId) { ClokartCatalog.categoryById(product.categoryId) }
    val sizes = product.sizes.ifEmpty { listOf("Standard") }
    val colors = product.colors.ifEmpty { listOf("Default") }
    val designs = product.designs.ifEmpty { listOf("Standard") }

    var selectedSize by remember(product.id) { mutableStateOf(sizes.first()) }
    var selectedColor by remember(product.id) { mutableStateOf(colors.first()) }
    var selectedDesign by remember(product.id) { mutableStateOf(designs.first()) }
    var quantity by remember(product.id) { mutableLongStateOf(1L) }

    val allImages = remember(product.id, product.imageBase64, product.galleryImages) {
        product.allImages()
    }
    val pageCount = allImages.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })

    val sameCategoryProducts = remember(product.id, product.categoryId, allProducts) {
        allProducts.filter { it.active && it.id != product.id && it.categoryId == product.categoryId }
    }
    val exploreMoreProducts = remember(product.id, product.categoryId, allProducts) {
        allProducts.filter { it.active && it.id != product.id && it.categoryId != product.categoryId }
            .sortedByDescending { it.featured }
            .take(16)
    }

    val discountPercent = if (product.originalPriceInr > product.priceInr) {
        (((product.originalPriceInr - product.priceInr) / product.originalPriceInr) * 100).toInt()
    } else 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category.shortTitle, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleWishlist,
                        modifier = Modifier.size(48.dp).testTag("detail_wishlist_button")
                    ) {
                        Icon(
                            imageVector = if (isWishlisted) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isWishlisted) "Remove from wishlist" else "Save to wishlist",
                            tint = if (isWishlisted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { shareClokartProduct(context, product, personalReferralCode) },
                        modifier = Modifier.size(48.dp).testTag("product_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share ${product.name}"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAddToCart(product, quantity, selectedSize, selectedColor, selectedDesign) },
                        enabled = !isBusy && product.stockCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("detail_add_to_cart")
                    ) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Cart")
                    }
                    Button(
                        onClick = { onBuyNow(product, quantity, selectedSize, selectedColor, selectedDesign) },
                        enabled = !isBusy && product.stockCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("detail_buy_now")
                    ) {
                        Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Buy Now")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Swipeable Multi-Angle Product Image Pager
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .testTag("product_image_pager")
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val imgBase64 = allImages.getOrNull(page).orEmpty()
                    ProductVisualArtwork(
                        categoryId = product.categoryId,
                        imageBase64 = imgBase64,
                        modifier = Modifier.fillMaxSize(),
                        iconSizeDp = 76
                    )
                }

                if (allImages.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Angle ${pagerState.currentPage + 1} / ${allImages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Clickable Multi-Angle Thumbnail Strip
            if (allImages.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("product_angle_thumbnails")
                ) {
                    itemsIndexed(allImages) { index, imgBase64 ->
                        val selected = pagerState.currentPage == index
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                                .testTag("product_angle_thumb_$index")
                        ) {
                            ProductVisualArtwork(
                                categoryId = product.categoryId,
                                imageBase64 = imgBase64,
                                modifier = Modifier.fillMaxSize(),
                                iconSizeDp = 24
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = category.accentColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${category.shortTitle} • ${product.subCategory}",
                        style = MaterialTheme.typography.labelMedium,
                        color = category.accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                val stockLabel = when {
                    product.stockCount <= 0L -> "Out of Stock"
                    product.stockCount <= 5L -> "Hurry! Only ${product.stockCount} left"
                    else -> "In Stock (${product.stockCount})"
                }
                val isLowOrOut = product.stockCount <= 5L
                Surface(
                    color = if (isLowOrOut) MaterialTheme.colorScheme.errorContainer else MintContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = stockLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLowOrOut) MaterialTheme.colorScheme.onErrorContainer else MintSuccess,
                        fontWeight = if (isLowOrOut) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = product.name,
                style = MaterialTheme.typography.headlineSmall
            )

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatInr(product.priceInr),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (product.originalPriceInr > product.priceInr) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = formatInr(product.originalPriceInr),
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = TextDecoration.LineThrough
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "$discountPercent% off",
                        style = MaterialTheme.typography.labelLarge,
                        color = MintSuccess,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (product.description.isNotBlank()) {
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Size Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Size", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sizes.forEach { size ->
                        FilterChip(
                            selected = selectedSize == size,
                            onClick = { selectedSize = size },
                            label = { Text(size) }
                        )
                    }
                }
            }

            // Color Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Color", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    colors.forEach { color ->
                        ColorSwatchChip(
                            colorName = color,
                            selected = selectedColor == color,
                            onClick = { selectedColor = color }
                        )
                    }
                }
            }

            // Design / Style Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Design / Style", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    designs.forEach { design ->
                        FilterChip(
                            selected = selectedDesign == design,
                            onClick = { selectedDesign = design },
                            label = { Text(design) }
                        )
                    }
                }
            }

            // Quantity Stepper
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quantity", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (quantity > 1L) quantity-- },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                        }
                        Text(
                            text = quantity.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        IconButton(
                            onClick = { if (quantity < product.stockCount.coerceAtMost(99L)) quantity++ },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                        }
                    }
                }
            }

            // Trivokart Assurances
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Use TRIVO10 (10% OFF), WELCOME100, or FREESHIP in Cart",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Free delivery on orders ₹999+ • Online & Cash on Delivery available", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = MintSuccess)
                        Spacer(Modifier.width(10.dp))
                        Text("Quality verified by Trivokart Founder & CEO Tribhuvan Goyal", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Endless Discovery Below Product Details (Similar + Explore More Across Trivokart)
            if (sameCategoryProducts.isNotEmpty() || exploreMoreProducts.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }

            if (sameCategoryProducts.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("similar_products_section")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = null,
                            tint = category.accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Similar in ${category.shortTitle} (${sameCategoryProducts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(sameCategoryProducts, key = { "sim_${it.id}" }) { other ->
                            ClokartProductCard(
                                product = other,
                                onClick = { onProductClick(other) },
                                onQuickAdd = { onQuickAdd(other) },
                                modifier = Modifier.width(174.dp),
                                isWishlisted = other.id in wishlistIds,
                                onToggleWishlist = { onToggleProductWishlist(other) }
                            )
                        }
                    }
                }
            }

            if (exploreMoreProducts.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("explore_more_products_section")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Explore More Across Trivokart",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Neeche scroll karke aur naye kapde, watches, gadgets aur daily essentials dekhein:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    exploreMoreProducts.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { other ->
                                ClokartProductCard(
                                    product = other,
                                    onClick = { onProductClick(other) },
                                    onQuickAdd = { onQuickAdd(other) },
                                    modifier = Modifier.weight(1f),
                                    isWishlisted = other.id in wishlistIds,
                                    onToggleWishlist = { onToggleProductWishlist(other) }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
