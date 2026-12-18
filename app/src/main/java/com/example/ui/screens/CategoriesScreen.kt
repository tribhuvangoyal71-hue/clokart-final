package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ClokartCatalog
import com.example.model.Product
import com.example.ui.components.CategoryVisualThumbnail
import com.example.ui.components.ClokartProductCard
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.viewmodel.UiState

@Composable
fun CategoriesScreen(
    selectedCategoryId: String,
    productsState: UiState<List<Product>>,
    wishlistIds: Set<String> = emptySet(),
    categoryImages: Map<String, String> = emptyMap(),
    isFounder: Boolean = false,
    onSelectCategory: (String) -> Unit,
    onProductClick: (Product) -> Unit,
    onQuickAdd: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit = {},
    onEditCategoryPhoto: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeCategory = remember(selectedCategoryId) {
        ClokartCatalog.categoryById(selectedCategoryId)
    }
    var selectedSubCategory by remember(selectedCategoryId) { mutableStateOf("All") }

    val allProducts = (productsState as? UiState.Success)?.data ?: emptyList()
    val categoryProducts = remember(allProducts, selectedCategoryId, selectedSubCategory) {
        allProducts.filter { product ->
            product.categoryId == selectedCategoryId &&
                (selectedSubCategory == "All" || product.subCategory.equals(selectedSubCategory, ignoreCase = true))
        }
    }
    val otherTrendingProducts = remember(allProducts, selectedCategoryId) {
        allProducts.filter { it.categoryId != selectedCategoryId }.take(6)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Strip
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "All Categories",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allProducts.size} Live Items",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "Left rail mein category chunein • Right side me products dekhein",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider()

        // Flipkart-Style Left Vertical Category Rail + Right Content Area
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Vertical Category Rail (full height)
            LazyColumn(
                modifier = Modifier
                    .width(96.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    .testTag("left_vertical_category_rail"),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(ClokartCatalog.categories, key = { it.id }) { cat ->
                    val isSelected = cat.id == selectedCategoryId
                    val customImg = categoryImages[cat.id].orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
                            )
                            .clickable { onSelectCategory(cat.id) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("category_chip_${cat.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) cat.accentColor else Color.Transparent)
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CategoryVisualThumbnail(
                                category = cat,
                                customImageBase64 = customImg,
                                sizeDp = 50,
                                iconSizeDp = 24,
                                cornerRadiusDp = 14
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = cat.shortTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) cat.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            VerticalDivider()

            // Right Side: Active Category Details, Subcategory Pills, Grid & Cross-Category Discovery
            AnimatedContent(
                targetState = activeCategory,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "category_transition",
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) { cat ->
                val catCustomImg = categoryImages[cat.id].orEmpty()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Category Hero Banner with Custom Category Image
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                cat.accentColor,
                                                cat.accentColor.copy(alpha = 0.78f)
                                            )
                                        )
                                    )
                                    .padding(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color.White.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                            modifier = Modifier.size(60.dp)
                                        ) {
                                            CategoryVisualThumbnail(
                                                category = cat,
                                                customImageBase64 = catCustomImg,
                                                sizeDp = 60,
                                                iconSizeDp = 28,
                                                cornerRadiusDp = 14
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cat.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = cat.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.92f),
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (isFounder && onEditCategoryPhoto != null) {
                                        OutlinedButton(
                                            onClick = { onEditCategoryPhoto(cat.id) },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("category_edit_photo_${cat.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (catCustomImg.isNotBlank()) "Change Category Photo (CEO)" else "Add Category Photo (CEO)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Step-by-step Category Guide
                    item {
                        ScreenGuideBanner(
                            title = "Category & Filter Guide",
                            steps = listOf(
                                "Left vertical rail se kisi bhi category (Clothes, Watches, Electric, etc.) par tap karein.",
                                "Upar ke filter pills se apna pasandida sub-type (e.g. Shirts, Saree, Bras & Panties) select karein.",
                                "Kisi bhi product par tap karein multiple angle photos aur neeche related items dekhne ke liye."
                            ),
                            testTag = "categories_guide_banner"
                        )
                    }

                    // Subcategory Filter Pills
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val subTabs = listOf("All") + cat.subCategories
                            items(subTabs) { sub ->
                                FilterChip(
                                    selected = selectedSubCategory == sub,
                                    onClick = { selectedSubCategory = sub },
                                    label = { Text(sub) }
                                )
                            }
                        }
                    }

                    when (productsState) {
                        is UiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item {
                                Text(
                                    text = productsState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (categoryProducts.isEmpty()) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp).fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CategoryVisualThumbnail(
                                                category = cat,
                                                customImageBase64 = catCustomImg,
                                                sizeDp = 52,
                                                iconSizeDp = 28
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = "No ${cat.shortTitle} items in \"$selectedSubCategory\" yet",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "CEO Tribhuvan Goyal can add products for ${cat.subCategories.take(3).joinToString(", ")} in CEO Vault.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(categoryProducts.chunked(2)) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { product ->
                                            ClokartProductCard(
                                                product = product,
                                                onClick = { onProductClick(product) },
                                                onQuickAdd = { onQuickAdd(product) },
                                                modifier = Modifier.weight(1f),
                                                isWishlisted = product.id in wishlistIds,
                                                onToggleWishlist = { onToggleWishlist(product) }
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }

                            if (otherTrendingProducts.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "More Across Trivokart",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(otherTrendingProducts.chunked(2)) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { product ->
                                            ClokartProductCard(
                                                product = product,
                                                onClick = { onProductClick(product) },
                                                onQuickAdd = { onQuickAdd(product) },
                                                modifier = Modifier.weight(1f),
                                                isWishlisted = product.id in wishlistIds,
                                                onToggleWishlist = { onToggleWishlist(product) }
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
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
