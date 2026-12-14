package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.AuthScreen
import com.example.data.ClokartRepository
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CeoAdminScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ClokartTheme
import com.example.ui.viewmodel.ClokartViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object ClokartRoutes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val CART = "cart"
    const val ORDERS = "orders"
    const val PRODUCT_DETAIL = "product_detail/{productId}"
    const val CHECKOUT = "checkout"
    const val PROFILE = "profile"
    const val CEO_ADMIN = "ceo_admin"

    fun productDetail(productId: String) = "product_detail/$productId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(ClokartRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomTab(ClokartRoutes.CATEGORIES, "Categories", Icons.Rounded.Category, Icons.Outlined.Category),
    BottomTab(ClokartRoutes.CART, "Cart", Icons.Rounded.ShoppingCart, Icons.Outlined.ShoppingCart),
    BottomTab(ClokartRoutes.ORDERS, "My Orders", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClokartTheme {
                ClokartAppRoot()
            }
        }
    }
}

@Composable
fun ClokartAppRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            ClokartAuthenticatedShell(user = user)
        }
    }
}

@Composable
private fun ClokartAuthenticatedShell(user: FirebaseUser) {
    val viewModel: ClokartViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ClokartViewModel(
                    repository = ClokartRepository(db),
                    currentUserId = user.uid,
                    currentUserEmail = user.email ?: "",
                    currentUserName = user.displayName ?: "",
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val customerOrdersState by viewModel.customerOrdersState.collectAsStateWithLifecycle()
    val adminProductsState by viewModel.adminProductsState.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val ceoVaultUnlocked by viewModel.ceoVaultUnlocked.collectAsStateWithLifecycle()
    val adminConfigLoaded by viewModel.adminConfigLoaded.collectAsStateWithLifecycle()
    val adminSecurityConfig by viewModel.adminSecurityConfig.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val cartItems = (cartState as? UiState.Success)?.data ?: emptyList()
    val cartCount = cartItems.sumOf { it.quantity }.toInt()
    val allProducts = (productsState as? UiState.Success)?.data ?: emptyList()
    val userProfile = (userProfileState as? UiState.Success)?.data

    val showPrimaryTabs = currentRoute in setOf(
        ClokartRoutes.HOME,
        ClokartRoutes.CATEGORIES,
        ClokartRoutes.CART,
        ClokartRoutes.ORDERS
    )

    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 720

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showPrimaryTabs && !useNavigationRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                if (tab.route == ClokartRoutes.CART && cartCount > 0) {
                                    BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                }
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("bottom_tab_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showPrimaryTabs && useNavigationRail) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                if (tab.route == ClokartRoutes.CART && cartCount > 0) {
                                    BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                }
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ClokartRoutes.HOME,
                    enterTransition = { fadeIn() },
                    exitTransition = { fadeOut() },
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()
                ) {
                    composable(ClokartRoutes.HOME) {
                        HomeScreen(
                            productsState = productsState,
                            searchQuery = searchQuery,
                            cartCount = cartCount,
                            isFounder = viewModel.isFounderAccount,
                            isBusy = isBusy,
                            onSearchChange = viewModel::updateSearchQuery,
                            onProfileClick = { navController.navigate(ClokartRoutes.PROFILE) },
                            onCartClick = { navController.navigate(ClokartRoutes.CART) },
                            onCategoryClick = { categoryId ->
                                viewModel.selectCategory(categoryId)
                                navController.navigate(ClokartRoutes.CATEGORIES)
                            },
                            onProductClick = { product ->
                                navController.navigate(ClokartRoutes.productDetail(product.id))
                            },
                            onQuickAdd = { product ->
                                viewModel.addToCart(
                                    product = product,
                                    quantity = 1L,
                                    selectedSize = product.sizes.firstOrNull() ?: "Standard",
                                    selectedColor = product.colors.firstOrNull() ?: "Default",
                                    selectedDesign = product.designs.firstOrNull() ?: "Classic"
                                )
                            },
                            onOpenCeoPortal = { navController.navigate(ClokartRoutes.CEO_ADMIN) },
                            onSeedCatalog = viewModel::adminSeedStarterCatalog
                        )
                    }

                    composable(ClokartRoutes.CATEGORIES) {
                        CategoriesScreen(
                            selectedCategoryId = selectedCategoryId,
                            productsState = productsState,
                            onSelectCategory = viewModel::selectCategory,
                            onProductClick = { product ->
                                navController.navigate(ClokartRoutes.productDetail(product.id))
                            },
                            onQuickAdd = { product ->
                                viewModel.addToCart(
                                    product = product,
                                    quantity = 1L,
                                    selectedSize = product.sizes.firstOrNull() ?: "Standard",
                                    selectedColor = product.colors.firstOrNull() ?: "Default",
                                    selectedDesign = product.designs.firstOrNull() ?: "Classic"
                                )
                            }
                        )
                    }

                    composable(
                        route = ClokartRoutes.PRODUCT_DETAIL,
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { entry ->
                        val productId = entry.arguments?.getString("productId") ?: ""
                        val product = allProducts.firstOrNull { it.id == productId }
                        ProductDetailScreen(
                            product = product,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onAddToCart = { prod, qty, size, color, design ->
                                viewModel.addToCart(prod, qty, size, color, design)
                            },
                            onBuyNow = { prod, qty, size, color, design ->
                                viewModel.addToCart(prod, qty, size, color, design) {
                                    navController.navigate(ClokartRoutes.CHECKOUT)
                                }
                            }
                        )
                    }

                    composable(ClokartRoutes.CART) {
                        val imageMap = remember(allProducts) {
                            allProducts.associate { it.id to it.imageBase64 }
                        }
                        CartScreen(
                            cartState = cartState,
                            productImagesById = imageMap,
                            onUpdateQuantity = viewModel::updateCartQuantity,
                            onRemoveItem = viewModel::removeCartItem,
                            onProceedToCheckout = { navController.navigate(ClokartRoutes.CHECKOUT) },
                            onExploreCatalog = { navController.navigate(ClokartRoutes.CATEGORIES) }
                        )
                    }

                    composable(ClokartRoutes.CHECKOUT) {
                        CheckoutScreen(
                            cartItems = cartItems,
                            initialProfile = userProfile,
                            currentUserId = viewModel.currentUserId,
                            currentUserEmail = viewModel.currentUserEmail,
                            currentUserName = viewModel.currentUserName,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onPlaceOrder = { profile, method, channel ->
                                viewModel.placeOrder(profile, cartItems, method, channel) {
                                    navController.navigate(ClokartRoutes.ORDERS) {
                                        popUpTo(ClokartRoutes.HOME)
                                    }
                                }
                            }
                        )
                    }

                    composable(ClokartRoutes.ORDERS) {
                        OrdersScreen(
                            ordersState = customerOrdersState,
                            isBusy = isBusy,
                            onCancelOrder = viewModel::cancelOrder,
                            onExploreCatalog = { navController.navigate(ClokartRoutes.CATEGORIES) }
                        )
                    }

                    composable(ClokartRoutes.PROFILE) {
                        ProfileScreen(
                            currentUserId = viewModel.currentUserId,
                            currentUserEmail = viewModel.currentUserEmail,
                            currentUserName = viewModel.currentUserName,
                            isFounder = viewModel.isFounderAccount,
                            profileState = userProfileState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onSaveProfile = { profile -> viewModel.saveCustomerProfile(profile) },
                            onOpenCeoPortal = { navController.navigate(ClokartRoutes.CEO_ADMIN) }
                        )
                    }

                    composable(ClokartRoutes.CEO_ADMIN) {
                        CeoAdminScreen(
                            isFounderAccount = viewModel.isFounderAccount,
                            currentUserEmail = viewModel.currentUserEmail,
                            vaultUnlocked = ceoVaultUnlocked,
                            adminConfigLoaded = adminConfigLoaded,
                            adminSecurityConfig = adminSecurityConfig,
                            adminProductsState = adminProductsState,
                            adminOrdersState = adminOrdersState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onLoadConfig = viewModel::loadAdminSecurityConfig,
                            onSetupPassword = viewModel::setupOrUpdateCeoPassword,
                            onUnlockVault = viewModel::unlockCeoVault,
                            onLockVault = viewModel::lockCeoVault,
                            onSaveProduct = viewModel::adminSaveProduct,
                            onDeleteProduct = viewModel::adminDeleteProduct,
                            onSeedCatalog = viewModel::adminSeedStarterCatalog,
                            onUpdateOrderStatus = viewModel::adminUpdateOrderStatus
                        )
                    }
                }
            }
        }
    }
}
