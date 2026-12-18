package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CLOKART_APP_LINK
import com.example.model.CategoryInfo
import com.example.model.ClokartCatalog
import com.example.model.ClokartPromotions
import com.example.model.FOUNDER_NAME
import com.example.model.Product
import com.example.model.PromoCoupon
import com.example.ui.components.CategoryVisualThumbnail
import com.example.ui.components.ClokartProductCard
import com.example.ui.components.ClokartReferAndShareCard
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.openClokartAppLink
import com.example.ui.components.shareClokartApp
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState

private enum class HomeShowcaseFilter(val label: String) {
    ALL("All"),
    DEALS("Top Deals %"),
    UNDER_999("Under ₹999"),
    SAVED("Saved")
}

@Composable
fun HomeScreen(
    productsState: UiState<List<Product>>,
    searchQuery: String,
    cartCount: Int,
    isFounder: Boolean,
    isDeliveryRider: Boolean = false,
    riderActiveOrdersCount: Int = 0,
    isBusy: Boolean,
    wishlistIds: Set<String> = emptySet(),
    recentlyViewedProducts: List<Product> = emptyList(),
    appliedCouponCode: String = "",
    personalReferralCode: String = "",
    categoryImages: Map<String, String> = emptyMap(),
    onSearchChange: (String) -> Unit,
    onProfileClick: () -> Unit,
    onCartClick: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onProductClick: (Product) -> Unit,
    onQuickAdd: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit = {},
    onApplyCoupon: (String) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onOpenCeoPortal: () -> Unit,
    onOpenDeliveryApp: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenPaymentHistory: () -> Unit = {},
    onOpenAppGuide: () -> Unit = {},
    onSeedCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showContent by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { showContent = true }
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(HomeShowcaseFilter.ALL) }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onSearchChange(spoken)
                onStatusMessage("Voice search: \"$spoken\"")
            }
        }
    }

    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val filteredProducts = remember(products, searchQuery) {
        if (searchQuery.isBlank()) {
            products
        } else {
            val q = searchQuery.trim().lowercase()
            products.filter {
                it.name.lowercase().contains(q) ||
                    it.subCategory.lowercase().contains(q) ||
                    it.description.lowercase().contains(q) ||
                    ClokartCatalog.categoryById(it.categoryId).title.lowercase().contains(q)
            }
        }
    }
    val megaDeals = remember(products) {
        products
            .filter { it.originalPriceInr > it.priceInr }
            .sortedByDescending { (it.originalPriceInr - it.priceInr) / it.originalPriceInr }
            .take(8)
    }
    val showcaseProducts = remember(products, selectedFilter, wishlistIds) {
        when (selectedFilter) {
            HomeShowcaseFilter.ALL -> products.sortedByDescending { it.featured }
            HomeShowcaseFilter.DEALS -> products
                .filter { it.originalPriceInr > it.priceInr }
                .sortedByDescending { (it.originalPriceInr - it.priceInr) / it.originalPriceInr }
            HomeShowcaseFilter.UNDER_999 -> products
                .filter { it.priceInr <= 999.0 }
                .sortedBy { it.priceInr }
            HomeShowcaseFilter.SAVED -> products.filter { it.id in wishlistIds }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header with Clokart Branding & Top-Right Profile Icon
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(IndigoPrimary, IndigoBright)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingBag,
                                        contentDescription = "Trivokart",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "TRIVOKART",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "By $FOUNDER_NAME • CEO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.84f)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { shareClokartApp(context, personalReferralCode) },
                                modifier = Modifier.size(48.dp).testTag("home_share_app_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share Trivokart App",
                                    tint = Color.White
                                )
                            }

                            IconButton(
                                onClick = onCartClick,
                                modifier = Modifier.size(48.dp).testTag("home_cart_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (cartCount > 0) {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = Color.White
                                            ) {
                                                Text(cartCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingCart,
                                        contentDescription = "Open Shopping Cart",
                                        tint = Color.White
                                    )
                                }
                            }

                            Spacer(Modifier.width(4.dp))

                            // Profile button strictly in Top-Right Corner
                            Surface(
                                onClick = onProfileClick,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_right_profile_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = "Profile and CEO Portal",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Product Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = "Search clothes, watches, AC, saree, sofa...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search products",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolkar product dhoondhein...")
                                        }
                                        try {
                                            voiceSearchLauncher.launch(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            onStatusMessage("Voice search is not supported on this device.")
                                        }
                                    },
                                    modifier = Modifier.testTag("home_voice_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Voice search",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_field")
                    )
                }
            }
        }

        // Animated Search Results vs Hero + Category Grid
        if (searchQuery.isNotBlank()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Results for \"$searchQuery\" (${filteredProducts.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = { onSearchChange("") }) {
                            Text("Clear")
                        }
                    }
                }
            }

            if (filteredProducts.isEmpty()) {
                item {
                    EmptySearchCard(
                        query = searchQuery,
                        onReset = { onSearchChange("") },
                        onAskAi = onOpenAiAssistant
                    )
                }
            } else {
                items(filteredProducts.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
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
        } else {
            // Hero Banner
            item {
                AnimatedVisibility(
                    visible = showContent,
                    enter = fadeIn() + slideInVertically { 20 }
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = IndigoPrimary),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_banner_1797194964520),
                                contentDescription = "Trivokart Grand Collection",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                IndigoPrimary.copy(alpha = 0.94f),
                                                IndigoPrimary.copy(alpha = 0.55f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(18.dp)
                                    .fillMaxWidth(0.62f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "FOUNDER'S PICK",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "10 Mega Categories",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "Fashion, Watches, Electronics & Home curated by $FOUNDER_NAME",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }

            // Trivokart AI Shopping Assistant Entry Card
            item {
                Card(
                    onClick = onOpenAiAssistant,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("open_ai_assistant_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Trivokart AI Assistant",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Trivokart AI Customer Support",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Live 24x7 help: UPI payments, refunds, delivery OTP & shopping",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenAiAssistant,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("Support AI")
                        }
                    }
                }
            }

            // App Guide & Step-by-Step Instructions Card
            item {
                Card(
                    onClick = onOpenAppGuide,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_app_guide_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.HelpOutline,
                                        contentDescription = "App Guide",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "App Guide & Refund Help",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Kaha se kya dabane par kya khulega — full step-by-step map",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenAppGuide,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("home_app_guide_button")
                        ) {
                            Text("Guide")
                        }
                    }
                }
            }

            // Customer Payment & Refund History quick entry
            item {
                Card(
                    onClick = onOpenPaymentHistory,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_payment_history_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = "Customer Payment History",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "My Payment & Refund History",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "UPI payments, UTR refs & cancelled order refunds",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenPaymentHistory,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("home_payment_history_button")
                        ) {
                            Text("History")
                        }
                    }
                }
            }

            // Trivokart Delivery Partner Login & Work — always outside CEO Vault
            item {
                Card(
                    onClick = onOpenDeliveryApp,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDeliveryRider) MintContainer else MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_delivery_app_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDeliveryRider) MintSuccess else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsBike,
                                        contentDescription = "Trivokart Delivery Partner",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isDeliveryRider) {
                                        "Rider Work Active ($riderActiveOrdersCount active)"
                                    } else {
                                        "Trivokart Delivery • Rider Login"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDeliveryRider) MintSuccess else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isDeliveryRider) {
                                        "Pickup hub, customer drop, Google Maps & SMS OTP"
                                    } else {
                                        "Company OTP dalkar rider login karein & delivery start karein"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenDeliveryApp,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDeliveryRider) MintSuccess else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("home_delivery_app_button")
                        ) {
                            Text(if (isDeliveryRider) "Open Work" else "Rider Login")
                        }
                    }
                }
            }

            // CEO Control Banner if Founder is signed in
            if (isFounder) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "CEO Mode Available",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Manage products, prices & orders",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Button(
                                onClick = onOpenCeoPortal,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("home_ceo_portal_button")
                            ) {
                                Text("CEO Vault")
                            }
                        }
                    }
                }
            }

            // Special Clokart Offers (1-Tap Coupons)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocalOffer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Trivokart Special Coupons",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Tap to apply",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(ClokartPromotions.coupons, key = { it.code }) { coupon ->
                            PromoCouponHomeCard(
                                coupon = coupon,
                                isSelected = appliedCouponCode.equals(coupon.code, ignoreCase = true),
                                onApply = { onApplyCoupon(coupon.code) }
                            )
                        }
                    }
                }
            }

            // Clean Colorful 2-Column Grid of All 10 Categories
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shop by Category",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = { onCategoryClick("clothes") }) {
                        Text("Explore All")
                    }
                }
            }

            items(ClokartCatalog.categories.chunked(2)) { catPair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    catPair.forEach { cat ->
                        CategoryGridTile(
                            category = cat,
                            customImageBase64 = categoryImages[cat.id].orEmpty(),
                            productCount = products.count { it.categoryId == cat.id },
                            onClick = { onCategoryClick(cat.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Mega Deals Strip (Top Discounts)
            if (megaDeals.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Mega Deals & Price Drops",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            TextButton(onClick = { selectedFilter = HomeShowcaseFilter.DEALS }) {
                                Text("See All")
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(megaDeals, key = { "deal_${it.id}" }) { product ->
                                ClokartProductCard(
                                    product = product,
                                    onClick = { onProductClick(product) },
                                    onQuickAdd = { onQuickAdd(product) },
                                    modifier = Modifier.width(174.dp),
                                    isWishlisted = product.id in wishlistIds,
                                    onToggleWishlist = { onToggleWishlist(product) }
                                )
                            }
                        }
                    }
                }
            }

            // Recently Viewed Strip
            if (recentlyViewedProducts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Recently Viewed",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentlyViewedProducts, key = { "recent_${it.id}" }) { product ->
                                ClokartProductCard(
                                    product = product,
                                    onClick = { onProductClick(product) },
                                    onQuickAdd = { onQuickAdd(product) },
                                    modifier = Modifier.width(174.dp),
                                    isWishlisted = product.id in wishlistIds,
                                    onToggleWishlist = { onToggleWishlist(product) }
                                )
                            }
                        }
                    }
                }
            }

            // Editorial Promo Strip
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PromoPhotoCard(
                            title = "Fashion & Formal",
                            subtitle = "Clothes, Sarees, Blazers & Shoes",
                            drawableRes = R.drawable.img_fashion_promo_1797194966673,
                            onClick = { onCategoryClick("formal") }
                        )
                    }
                    item {
                        PromoPhotoCard(
                            title = "Smart Home & Tech",
                            subtitle = "Appliances, Voice Lights & Kitchen",
                            drawableRes = R.drawable.img_home_tech_promo_1797194967179,
                            onClick = { onCategoryClick("electric") }
                        )
                    }
                }
            }

            // Featured & Live Storefront Products + Quick Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Trending on Trivokart",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Text(
                            text = "${showcaseProducts.size} items",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(HomeShowcaseFilter.entries) { filter ->
                            val label = if (filter == HomeShowcaseFilter.SAVED) {
                                "Saved (${wishlistIds.size})"
                            } else {
                                filter.label
                            }
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                leadingIcon = if (filter == HomeShowcaseFilter.SAVED) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = { Text(label) },
                                modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (productsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = productsState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (products.isEmpty()) {
                        item {
                            EmptyInventoryHomeCard(
                                isFounder = isFounder,
                                isBusy = isBusy,
                                onSeedCatalog = onSeedCatalog,
                                onOpenCeoPortal = onOpenCeoPortal
                            )
                        }
                    } else if (showcaseProducts.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = if (selectedFilter == HomeShowcaseFilter.SAVED) {
                                            "No Saved Wishlist Items Yet"
                                        } else {
                                            "No items match this filter"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (selectedFilter == HomeShowcaseFilter.SAVED) {
                                            "Tap the heart icon on any product to save your favorites for later."
                                        } else {
                                            "Switch back to All to browse every item across 10 categories."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    TextButton(onClick = { selectedFilter = HomeShowcaseFilter.ALL }) {
                                        Text("Show All Products")
                                    }
                                }
                            }
                        }
                    } else {
                        items(showcaseProducts.chunked(2)) { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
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

            item {
                ClokartReferAndShareCard(
                    referralCode = personalReferralCode.ifBlank { "TRIVO10" },
                    onShareWithFriends = { shareClokartApp(context, personalReferralCode) },
                    onCopyCode = {
                        val code = personalReferralCode.ifBlank { "TRIVO10" }
                        copyTextToClipboard(context, "Trivokart Referral Code", code)
                        onStatusMessage("Referral code $code copied!")
                    },
                    onCopyLink = {
                        copyTextToClipboard(context, "Trivokart App Link", CLOKART_APP_LINK)
                        onStatusMessage("Trivokart app link copied!")
                    },
                    onOpenLink = { openClokartAppLink(context) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun CategoryGridTile(
    category: CategoryInfo,
    customImageBase64: String,
    productCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = category.accentColor.copy(alpha = 0.11f)
        ),
        modifier = modifier.testTag("home_category_${category.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryVisualThumbnail(
                category = category,
                customImageBase64 = customImageBase64,
                sizeDp = 46,
                iconSizeDp = 24,
                cornerRadiusDp = 14
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.shortTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (productCount > 0) "$productCount items" else "${category.subCategories.size} types",
                    style = MaterialTheme.typography.labelSmall,
                    color = category.accentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PromoPhotoCard(
    title: String,
    subtitle: String,
    drawableRes: Int,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.width(260.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(136.dp)) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptySearchCard(query: String, onReset: () -> Unit, onAskAi: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "No matches for \"$query\"",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Try searching shirt, saree, watch, goggles, fan, or ask Trivokart AI.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onReset) {
                    Text("Reset Search")
                }
                Button(onClick = onAskAi, shape = RoundedCornerShape(12.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Ask Trivokart AI")
                }
            }
        }
    }
}

@Composable
private fun EmptyInventoryHomeCard(
    isFounder: Boolean,
    isBusy: Boolean,
    onSeedCatalog: () -> Unit,
    onOpenCeoPortal: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Trivokart Storefront Ready",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isFounder) {
                    "You are signed in as Founder $FOUNDER_NAME. Launch the starter catalog across all 10 categories or add your own products in the CEO Vault."
                } else {
                    "Founder $FOUNDER_NAME is updating inventory. Check back shortly for fresh arrivals across all 10 categories!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isFounder) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSeedCatalog,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("seed_catalog_button")
                    ) {
                        Text(if (isBusy) "Loading..." else "Load 10-Category Catalog")
                    }
                    TextButton(onClick = onOpenCeoPortal) {
                        Text("Open CEO Vault")
                    }
                }
            }
        }
    }
}

@Composable
private fun PromoCouponHomeCard(
    coupon: PromoCoupon,
    isSelected: Boolean,
    onApply: () -> Unit
) {
    Card(
        onClick = onApply,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MintContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        ),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MintSuccess) else null,
        modifier = Modifier
            .width(214.dp)
            .testTag("home_coupon_${coupon.code}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) MintSuccess else MaterialTheme.colorScheme.secondary
                ) {
                    Text(
                        text = coupon.code,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = if (isSelected) "Applied" else "Apply",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MintSuccess else MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = coupon.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = coupon.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

