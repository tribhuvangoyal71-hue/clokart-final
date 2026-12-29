package com.example

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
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
import com.example.auth.AuthPortalMode
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.ClokartRepository
import com.example.model.StaffRole
import com.example.ui.screens.AdminCustomerPaymentsScreen
import com.example.ui.screens.AdminCustomersScreen
import com.example.ui.screens.AdminEmployeeDetailScreen
import com.example.ui.screens.AdminEmployeesDirectoryScreen
import com.example.ui.screens.AdminRidersDirectoryScreen
import com.example.ui.screens.AdminSuppliersScreen
import com.example.ui.screens.AdminWarehousesScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AppGuideScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CeoAdminScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.CustomerPaymentHistoryScreen
import com.example.ui.screens.CustomerPhoneGateScreen
import com.example.ui.screens.DeliveryPartnerScreen
import com.example.ui.screens.EmployeeDeskScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ClokartTheme
import com.example.ui.viewmodel.AiShoppingViewModel
import com.example.ui.viewmodel.AiSupportContext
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
    const val EMPLOYEE_DESK = "employee_desk"
    const val AI_ASSISTANT = "ai_assistant"
    const val DELIVERY_APP = "delivery_app"
    const val PAYMENT_HISTORY = "payment_history"
    const val APP_GUIDE = "app_guide"
    const val ADMIN_CUSTOMERS = "admin_customers"
    const val ADMIN_CUSTOMER_PAYMENTS = "admin_customer_payments"
    const val ADMIN_EMPLOYEES = "admin_employees"
    const val ADMIN_EMPLOYEE_DETAIL = "admin_employee_detail/{empEmail}"
    const val ADMIN_SUPPLIERS = "admin_suppliers"
    const val ADMIN_WAREHOUSES = "admin_warehouses"
    const val ADMIN_RIDERS = "admin_riders"

    fun productDetail(productId: String) = "product_detail/$productId"
    fun employeeDetail(email: String) = "admin_employee_detail/${Uri.encode(email.trim().lowercase())}"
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
        configureAppCheck(this, intent)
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
    val context = LocalContext.current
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
            portalMode = AuthPortalMode.CUSTOMER,
            onSwitchPortal = {
                context.startActivity(Intent(context, DeliveryActivity::class.java))
            },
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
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
    val aiViewModel: AiShoppingViewModel = viewModel(key = "ai_${user.uid}")

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val categoryImagesMap by viewModel.categoryImagesMap.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val customerOrdersState by viewModel.customerOrdersState.collectAsStateWithLifecycle()
    val customerPaymentHistoryState by viewModel.customerPaymentHistoryState.collectAsStateWithLifecycle()
    val customerDeliveryOtps by viewModel.customerDeliveryOtps.collectAsStateWithLifecycle()
    val myRiderProfile by viewModel.myRiderProfile.collectAsStateWithLifecycle()
    val myDeliveryRequest by viewModel.myDeliveryRequest.collectAsStateWithLifecycle()
    val myStaffProfile by viewModel.myStaffProfile.collectAsStateWithLifecycle()
    val isAuthorizedEmployee by viewModel.isAuthorizedEmployee.collectAsStateWithLifecycle()
    val riderAssignedOrdersState by viewModel.riderAssignedOrdersState.collectAsStateWithLifecycle()
    val riderCodSettlements by viewModel.riderCodSettlementsState.collectAsStateWithLifecycle()
    val adminProductsState by viewModel.adminProductsState.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()
    val adminDeliveryPartnersState by viewModel.adminDeliveryPartnersState.collectAsStateWithLifecycle()
    val adminDeliveryRequestsState by viewModel.adminDeliveryRequestsState.collectAsStateWithLifecycle()
    val adminActivationOtps by viewModel.adminActivationOtps.collectAsStateWithLifecycle()
    val adminStaffEmployeesState by viewModel.adminStaffEmployeesState.collectAsStateWithLifecycle()
    val staffDirectoryState by viewModel.staffDirectoryState.collectAsStateWithLifecycle()
    val staffCustomersState by viewModel.staffCustomersState.collectAsStateWithLifecycle()
    val warehousesState by viewModel.warehousesState.collectAsStateWithLifecycle()
    val suppliersState by viewModel.suppliersState.collectAsStateWithLifecycle()
    val supplierTransactionsState by viewModel.supplierTransactionsState.collectAsStateWithLifecycle()
    val adminSalaryPayoutsState by viewModel.adminSalaryPayoutsState.collectAsStateWithLifecycle()
    val mySalaryPayoutsState by viewModel.mySalaryPayoutsState.collectAsStateWithLifecycle()
    val staffCodSettlementsState by viewModel.staffCodSettlementsState.collectAsStateWithLifecycle()
    val ceoSecretVaultState by viewModel.ceoSecretVaultState.collectAsStateWithLifecycle()
    val adminLogsState by viewModel.adminLogsState.collectAsStateWithLifecycle()
    val merchantUpiSettings by viewModel.merchantUpiSettings.collectAsStateWithLifecycle()
    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val aiUiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val aiCloudNotice by aiViewModel.cloudStatusNotice.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val ceoVaultUnlocked by viewModel.ceoVaultUnlocked.collectAsStateWithLifecycle()
    val vaultFreshVerifiedAtMs by viewModel.vaultFreshVerifiedAtMs.collectAsStateWithLifecycle()
    val adminConfigLoaded by viewModel.adminConfigLoaded.collectAsStateWithLifecycle()
    val adminSecurityConfig by viewModel.adminSecurityConfig.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val wishlistIds by viewModel.wishlistIds.collectAsStateWithLifecycle()
    val recentlyViewedIds by viewModel.recentlyViewedIds.collectAsStateWithLifecycle()
    val appliedCouponCode by viewModel.appliedCouponCode.collectAsStateWithLifecycle()
    val lastGeneratedRiderOtp by viewModel.lastGeneratedRiderOtp.collectAsStateWithLifecycle()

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
    val cartSubtotal = remember(cartItems) { cartItems.sumOf { it.priceInr * it.quantity } }
    val allProducts = (productsState as? UiState.Success)?.data ?: emptyList()
    val recentlyViewedProducts = remember(recentlyViewedIds, allProducts) {
        recentlyViewedIds.mapNotNull { id -> allProducts.firstOrNull { it.id == id } }
    }
    val userProfile = (userProfileState as? UiState.Success)?.data
    val activeWarehouses = (warehousesState as? UiState.Success)?.data ?: emptyList()
    val liveCustomerOrders = (customerOrdersState as? UiState.Success)?.data ?: emptyList()
    val liveCustomerPaymentRecords = (customerPaymentHistoryState as? UiState.Success)?.data ?: emptyList()

    if (userProfileState is UiState.Loading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (userProfile == null || !userProfile.hasVerifiedPhone()) {
        CustomerPhoneGateScreen(
            currentUserId = viewModel.currentUserId,
            currentUserEmail = viewModel.currentUserEmail,
            currentUserName = viewModel.currentUserName,
            existingProfile = userProfile,
            isBusy = isBusy,
            onSaveProfile = { profile -> viewModel.saveCustomerProfile(profile) },
            onOpenDeliveryApp = {
                context.startActivity(Intent(context, DeliveryActivity::class.java))
            },
            onSignOut = { signOut(credentialManager, scope) }
        )
        return
    }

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
                        val activeRiderOrders = ((riderAssignedOrdersState as? UiState.Success)?.data ?: emptyList())
                            .count { it.status in setOf("PLACED", "PACKING", "SHIPPED") }
                        HomeScreen(
                            productsState = productsState,
                            searchQuery = searchQuery,
                            cartCount = cartCount,
                            isFounder = viewModel.isFounderAccount,
                            isDeliveryRider = myRiderProfile?.active == true,
                            riderActiveOrdersCount = activeRiderOrders,
                            isBusy = isBusy,
                            wishlistIds = wishlistIds,
                            recentlyViewedProducts = recentlyViewedProducts,
                            appliedCouponCode = appliedCouponCode,
                            personalReferralCode = viewModel.personalReferralCode,
                            categoryImages = categoryImagesMap,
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
                            onToggleWishlist = viewModel::toggleWishlist,
                            onApplyCoupon = { code -> viewModel.applyCoupon(code, cartSubtotal) },
                            onStatusMessage = viewModel::showStatusMessage,
                            onOpenCeoPortal = { navController.navigate(ClokartRoutes.CEO_ADMIN) },
                            onOpenDeliveryApp = { navController.navigate(ClokartRoutes.DELIVERY_APP) },
                            onOpenAiAssistant = { navController.navigate(ClokartRoutes.AI_ASSISTANT) },
                            onOpenPaymentHistory = { navController.navigate(ClokartRoutes.PAYMENT_HISTORY) },
                            onOpenAppGuide = { navController.navigate(ClokartRoutes.APP_GUIDE) },
                            onSeedCatalog = viewModel::adminSeedStarterCatalog
                        )
                    }

                    composable(ClokartRoutes.CATEGORIES) {
                        CategoriesScreen(
                            selectedCategoryId = selectedCategoryId,
                            productsState = productsState,
                            wishlistIds = wishlistIds,
                            categoryImages = categoryImagesMap,
                            isFounder = viewModel.isFounderAccount,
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
                            },
                            onToggleWishlist = viewModel::toggleWishlist,
                            onEditCategoryPhoto = { categoryId ->
                                viewModel.selectCategory(categoryId)
                                navController.navigate(ClokartRoutes.CEO_ADMIN)
                            }
                        )
                    }

                    composable(
                        route = ClokartRoutes.PRODUCT_DETAIL,
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { entry ->
                        val productId = entry.arguments?.getString("productId") ?: ""
                        LaunchedEffect(productId) {
                            if (productId.isNotBlank()) {
                                viewModel.markProductViewed(productId)
                            }
                        }
                        val product = allProducts.firstOrNull { it.id == productId }
                        ProductDetailScreen(
                            product = product,
                            isBusy = isBusy,
                            isWishlisted = product != null && product.id in wishlistIds,
                            personalReferralCode = viewModel.personalReferralCode,
                            allProducts = allProducts,
                            wishlistIds = wishlistIds,
                            onBack = { navController.popBackStack() },
                            onToggleWishlist = {
                                if (product != null) viewModel.toggleWishlist(product)
                            },
                            onAddToCart = { prod, qty, size, color, design ->
                                viewModel.addToCart(prod, qty, size, color, design)
                            },
                            onBuyNow = { prod, qty, size, color, design ->
                                viewModel.addToCart(prod, qty, size, color, design) {
                                    navController.navigate(ClokartRoutes.CHECKOUT)
                                }
                            },
                            onProductClick = { nextProduct ->
                                navController.navigate(ClokartRoutes.productDetail(nextProduct.id))
                            },
                            onQuickAdd = { p ->
                                viewModel.addToCart(
                                    product = p,
                                    quantity = 1L,
                                    selectedSize = p.sizes.firstOrNull() ?: "Standard",
                                    selectedColor = p.colors.firstOrNull() ?: "Default",
                                    selectedDesign = p.designs.firstOrNull() ?: "Classic"
                                )
                            },
                            onToggleProductWishlist = viewModel::toggleWishlist
                        )
                    }

                    composable(ClokartRoutes.CART) {
                        val imageMap = remember(allProducts) {
                            allProducts.associate { it.id to it.imageBase64 }
                        }
                        CartScreen(
                            cartState = cartState,
                            productImagesById = imageMap,
                            appliedCouponCode = appliedCouponCode,
                            onUpdateQuantity = viewModel::updateCartQuantity,
                            onRemoveItem = viewModel::removeCartItem,
                            onApplyCoupon = viewModel::applyCoupon,
                            onClearCoupon = viewModel::clearCoupon,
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
                            appliedCouponCode = appliedCouponCode,
                            merchantUpiSettings = merchantUpiSettings,
                            onBack = { navController.popBackStack() },
                            onPlaceOrder = { profile, method, channel, utr, upiSuccess ->
                                viewModel.placeOrder(
                                    profile = profile,
                                    cartItems = cartItems,
                                    paymentMethod = method,
                                    onlineChannel = channel,
                                    upiTxnRef = utr,
                                    upiPaidDirectly = upiSuccess
                                ) {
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
                            customerDeliveryOtps = customerDeliveryOtps,
                            onCancelOrder = { order, reason, refundUpiId ->
                                viewModel.cancelOrder(order, reason, refundUpiId)
                            },
                            onRequestRefund = viewModel::requestCancellationRefund,
                            onRequestReturn = viewModel::requestReturnOrReplacement,
                            onOpenPaymentHistory = { navController.navigate(ClokartRoutes.PAYMENT_HISTORY) },
                            onExploreCatalog = { navController.navigate(ClokartRoutes.CATEGORIES) },
                            onStatusMessage = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.PAYMENT_HISTORY) {
                        CustomerPaymentHistoryScreen(
                            paymentHistoryState = customerPaymentHistoryState,
                            ordersState = customerOrdersState,
                            merchantUpiSettings = merchantUpiSettings,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onRequestRefund = viewModel::requestCancellationRefund,
                            onGoToOrders = { navController.navigate(ClokartRoutes.ORDERS) },
                            onStatusMessage = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.PROFILE) {
                        ProfileScreen(
                            currentUserId = viewModel.currentUserId,
                            currentUserEmail = viewModel.currentUserEmail,
                            currentUserName = viewModel.currentUserName,
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            employeeRoleLabel = myStaffProfile?.let { StaffRole.fromRaw(it.role).label }.orEmpty(),
                            isDeliveryRider = myRiderProfile?.active == true,
                            profileState = userProfileState,
                            isBusy = isBusy,
                            personalReferralCode = viewModel.personalReferralCode,
                            onBack = { navController.popBackStack() },
                            onSaveProfile = { profile -> viewModel.saveCustomerProfile(profile) },
                            onStatusMessage = viewModel::showStatusMessage,
                            onOpenCeoPortal = { navController.navigate(ClokartRoutes.CEO_ADMIN) },
                            onOpenEmployeeDesk = { navController.navigate(ClokartRoutes.EMPLOYEE_DESK) },
                            onOpenDeliveryApp = { navController.navigate(ClokartRoutes.DELIVERY_APP) },
                            onOpenPaymentHistory = { navController.navigate(ClokartRoutes.PAYMENT_HISTORY) },
                            onOpenAppGuide = { navController.navigate(ClokartRoutes.APP_GUIDE) }
                        )
                    }

                    composable(ClokartRoutes.CEO_ADMIN) {
                        CeoAdminScreen(
                            isFounderAccount = viewModel.isFounderAccount,
                            currentUserEmail = viewModel.currentUserEmail,
                            vaultUnlocked = ceoVaultUnlocked,
                            vaultFreshVerifiedAtMs = vaultFreshVerifiedAtMs,
                            adminConfigLoaded = adminConfigLoaded,
                            adminSecurityConfig = adminSecurityConfig,
                            adminProductsState = adminProductsState,
                            adminOrdersState = adminOrdersState,
                            adminDeliveryPartnersState = adminDeliveryPartnersState,
                            adminDeliveryRequestsState = adminDeliveryRequestsState,
                            adminActivationOtps = adminActivationOtps,
                            staffEmployeesState = adminStaffEmployeesState,
                            adminSalaryPayoutsState = adminSalaryPayoutsState,
                            codSettlementsState = staffCodSettlementsState,
                            ceoSecretVaultState = ceoSecretVaultState,
                            adminLogsState = adminLogsState,
                            merchantUpiSettings = merchantUpiSettings,
                            lastGeneratedRiderOtp = lastGeneratedRiderOtp,
                            categoryImages = categoryImagesMap,
                            warehouses = activeWarehouses,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onLoadConfig = viewModel::loadAdminSecurityConfig,
                            onSetupPassword = viewModel::setupOrUpdateCeoPassword,
                            onUnlockVault = viewModel::unlockCeoVault,
                            onFastUnlockVault = viewModel::unlockCeoVaultFast,
                            onMarkVaultFreshVerified = viewModel::markVaultFreshVerified,
                            onVerifyVaultWithTotp = viewModel::verifyVaultWithTotpCode,
                            onEnableTwoFactor = viewModel::enableTwoFactor,
                            onDisableTwoFactor = viewModel::disableTwoFactor,
                            onToggleBiometricQuick = viewModel::toggleBiometricQuick,
                            onSaveCeoSecretEntry = viewModel::adminSaveCeoSecretEntry,
                            onDeleteCeoSecretEntry = viewModel::adminDeleteCeoSecretEntry,
                            onLockVault = viewModel::lockCeoVault,
                            onSaveProduct = viewModel::adminSaveProduct,
                            onDeleteProduct = viewModel::adminDeleteProduct,
                            onSeedCatalog = viewModel::adminSeedStarterCatalog,
                            onSaveCategoryPhoto = viewModel::adminSaveCategoryPhoto,
                            onUpdateOrderStatus = viewModel::adminUpdateOrderStatus,
                            onDispatchOrder = viewModel::adminDispatchOrder,
                            onSaveDeliveryPartner = viewModel::adminSaveDeliveryPartner,
                            onIssueDirectRiderInvite = viewModel::adminIssueDirectRiderInvite,
                            onApproveRiderRequest = viewModel::adminApproveRiderRequest,
                            onRejectRiderRequest = viewModel::adminRejectRiderRequest,
                            onToggleDeliveryPartnerActive = viewModel::adminToggleDeliveryPartnerActive,
                            onUpdateRiderCodLimit = viewModel::staffUpdateRiderCodLimit,
                            onDeleteDeliveryPartner = viewModel::adminDeleteDeliveryPartner,
                            onAssignOwnRider = viewModel::adminAssignOwnRider,
                            onSaveStaffEmployee = { name, email, phone, role, upiId ->
                                viewModel.adminSaveStaffEmployee(
                                    name = name,
                                    email = email,
                                    phone = phone,
                                    role = role,
                                    upiId = upiId
                                )
                            },
                            onToggleStaffEmployeeActive = viewModel::adminToggleStaffEmployeeActive,
                            onDeleteStaffEmployee = viewModel::adminDeleteStaffEmployee,
                            onPayEmployeeSalary = { emp, month, base, bonus, ded, mode, ref, upi, notes, onPaid ->
                                viewModel.adminPayEmployeeSalary(
                                    employee = emp,
                                    salaryMonth = month,
                                    baseSalaryInr = base,
                                    bonusInr = bonus,
                                    deductionInr = ded,
                                    paymentMode = mode,
                                    transactionRef = ref,
                                    employeeUpiId = upi,
                                    notes = notes,
                                    onPaid = onPaid
                                )
                            },
                            onVerifyCodSettlement = viewModel::staffVerifyCodSettlement,
                            onDismissGeneratedRiderOtp = viewModel::clearLastGeneratedRiderOtp,
                            onOpenDeliveryApp = { navController.navigate(ClokartRoutes.DELIVERY_APP) },
                            onOpenCustomersPage = { navController.navigate(ClokartRoutes.ADMIN_CUSTOMERS) },
                            onOpenCustomerPaymentsPage = { navController.navigate(ClokartRoutes.ADMIN_CUSTOMER_PAYMENTS) },
                            onOpenEmployeesDirectory = { navController.navigate(ClokartRoutes.ADMIN_EMPLOYEES) },
                            onOpenSuppliersPage = { navController.navigate(ClokartRoutes.ADMIN_SUPPLIERS) },
                            onOpenWarehousesPage = { navController.navigate(ClokartRoutes.ADMIN_WAREHOUSES) },
                            onOpenRidersPage = { navController.navigate(ClokartRoutes.ADMIN_RIDERS) },
                            onOpenAppGuide = { navController.navigate(ClokartRoutes.APP_GUIDE) },
                            onSaveMerchantUpi = viewModel::adminSaveMerchantUpiSettings,
                            onConfirmUpiPayment = viewModel::adminConfirmUpiPayment,
                            onProcessRefund = viewModel::adminProcessRefund,
                            onHandleReturn = viewModel::adminHandleReturn,
                            onRestockCancelledOrder = viewModel::adminRestockCancelledOrder,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.EMPLOYEE_DESK) {
                        EmployeeDeskScreen(
                            staffProfile = myStaffProfile,
                            isFounder = viewModel.isFounderAccount,
                            currentUserEmail = viewModel.currentUserEmail,
                            ordersState = adminOrdersState,
                            ridersState = adminDeliveryPartnersState,
                            riderRequestsState = adminDeliveryRequestsState,
                            activationOtps = adminActivationOtps,
                            codSettlementsState = staffCodSettlementsState,
                            mySalaryPayoutsState = mySalaryPayoutsState,
                            lastGeneratedRiderOtp = lastGeneratedRiderOtp,
                            warehouses = activeWarehouses,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onApproveRiderRequest = viewModel::adminApproveRiderRequest,
                            onRejectRiderRequest = viewModel::adminRejectRiderRequest,
                            onIssueDirectRiderInvite = viewModel::adminIssueDirectRiderInvite,
                            onToggleRiderActive = viewModel::adminToggleDeliveryPartnerActive,
                            onUpdateRiderCodLimit = viewModel::staffUpdateRiderCodLimit,
                            onAssignOwnRider = viewModel::adminAssignOwnRider,
                            onVerifyCodSettlement = viewModel::staffVerifyCodSettlement,
                            onConfirmSalaryReceipt = viewModel::employeeConfirmSalaryReceipt,
                            onDismissGeneratedRiderOtp = viewModel::clearLastGeneratedRiderOtp,
                            onOpenCustomersPage = { navController.navigate(ClokartRoutes.ADMIN_CUSTOMERS) },
                            onOpenCustomerPaymentsPage = { navController.navigate(ClokartRoutes.ADMIN_CUSTOMER_PAYMENTS) },
                            onOpenEmployeesDirectory = { navController.navigate(ClokartRoutes.ADMIN_EMPLOYEES) },
                            onOpenSuppliersPage = { navController.navigate(ClokartRoutes.ADMIN_SUPPLIERS) },
                            onOpenWarehousesPage = { navController.navigate(ClokartRoutes.ADMIN_WAREHOUSES) },
                            onOpenRidersPage = { navController.navigate(ClokartRoutes.ADMIN_RIDERS) },
                            onOpenAppGuide = { navController.navigate(ClokartRoutes.APP_GUIDE) },
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.DELIVERY_APP) {
                        DeliveryPartnerScreen(
                            currentUserEmail = viewModel.currentUserEmail,
                            currentUserName = viewModel.currentUserName,
                            isFounder = viewModel.isFounderAccount,
                            riderProfile = myRiderProfile,
                            myDeliveryRequest = myDeliveryRequest,
                            assignedOrdersState = riderAssignedOrdersState,
                            codSettlements = riderCodSettlements,
                            merchantUpiSettings = merchantUpiSettings,
                            warehouses = activeWarehouses,
                            isBusy = isBusy,
                            isStandaloneApp = false,
                            onBackToStore = { navController.popBackStack() },
                            onStartDelivery = viewModel::riderStartDelivery,
                            onGenerateAndSendDeliveryOtp = viewModel::riderGenerateAndSendDeliveryOtp,
                            onCompleteDeliveryWithOtp = viewModel::riderCompleteDelivery,
                            onSubmitOnboardingRequest = viewModel::submitRiderOnboardingRequest,
                            onVerifyOnboardingOtp = { otp, face, phone, emerg, id4 ->
                                viewModel.verifyAndActivateRiderOtp(otp, face, phone, emerg, id4)
                            },
                            onSubmitCodSettlement = viewModel::riderSubmitCodSettlement,
                            onToggleOnline = viewModel::riderToggleOnlineStatus,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.AI_ASSISTANT) {
                        AiAssistantScreen(
                            messages = aiMessages,
                            uiState = aiUiState,
                            liveProducts = allProducts,
                            onBack = { navController.popBackStack() },
                            onSendMessage = { query ->
                                val supportContext = AiSupportContext(
                                    userProfile = userProfile,
                                    customerOrders = liveCustomerOrders,
                                    paymentRecords = liveCustomerPaymentRecords,
                                    deliveryOtps = customerDeliveryOtps,
                                    merchantUpiSettings = merchantUpiSettings,
                                    activeRiderProfile = myRiderProfile
                                )
                                aiViewModel.sendMessage(query, allProducts, supportContext)
                            },
                            onClearChat = aiViewModel::clearChat,
                            onProductClick = { product ->
                                navController.navigate(ClokartRoutes.productDetail(product.id))
                            },
                            onStatusMessage = viewModel::showStatusMessage,
                            cloudStatusNotice = aiCloudNotice,
                            onOpenPaymentHistory = { navController.navigate(ClokartRoutes.PAYMENT_HISTORY) },
                            onOpenOrders = { navController.navigate(ClokartRoutes.ORDERS) },
                            onOpenAppGuide = { navController.navigate(ClokartRoutes.APP_GUIDE) },
                            onOpenCategories = { navController.navigate(ClokartRoutes.CATEGORIES) }
                        )
                    }

                    composable(ClokartRoutes.APP_GUIDE) {
                        AppGuideScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            isDeliveryRider = myRiderProfile?.active == true,
                            onBack = { navController.popBackStack() },
                            onOpenCategories = { navController.navigate(ClokartRoutes.CATEGORIES) },
                            onOpenPaymentHistory = { navController.navigate(ClokartRoutes.PAYMENT_HISTORY) },
                            onOpenOrders = { navController.navigate(ClokartRoutes.ORDERS) },
                            onOpenAiSupport = { navController.navigate(ClokartRoutes.AI_ASSISTANT) },
                            onOpenDeliveryApp = { navController.navigate(ClokartRoutes.DELIVERY_APP) },
                            onOpenCustomers = { navController.navigate(ClokartRoutes.ADMIN_CUSTOMERS) },
                            onOpenCustomerPayments = { navController.navigate(ClokartRoutes.ADMIN_CUSTOMER_PAYMENTS) },
                            onOpenEmployees = { navController.navigate(ClokartRoutes.ADMIN_EMPLOYEES) },
                            onOpenSuppliers = { navController.navigate(ClokartRoutes.ADMIN_SUPPLIERS) },
                            onOpenWarehouses = { navController.navigate(ClokartRoutes.ADMIN_WAREHOUSES) },
                            onOpenRiders = { navController.navigate(ClokartRoutes.ADMIN_RIDERS) },
                            onOpenCeoVault = { navController.navigate(ClokartRoutes.CEO_ADMIN) }
                        )
                    }

                    composable(ClokartRoutes.ADMIN_CUSTOMERS) {
                        AdminCustomersScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            customersState = staffCustomersState,
                            ordersState = adminOrdersState,
                            onBack = { navController.popBackStack() },
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.ADMIN_CUSTOMER_PAYMENTS) {
                        AdminCustomerPaymentsScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            ordersState = adminOrdersState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onConfirmUpiPayment = viewModel::adminConfirmUpiPayment,
                            onProcessRefund = viewModel::adminProcessRefund,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.ADMIN_EMPLOYEES) {
                        AdminEmployeesDirectoryScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            staffEmployeesState = staffDirectoryState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onOpenEmployeeDetail = { empEmail ->
                                navController.navigate(ClokartRoutes.employeeDetail(empEmail))
                            },
                            onSaveEmployee = { name, email, phone, role, active, upiId, photoBase64, monthlySalaryInr, departmentNote ->
                                viewModel.adminSaveStaffEmployee(
                                    name = name,
                                    email = email,
                                    phone = phone,
                                    role = role,
                                    active = active,
                                    upiId = upiId,
                                    photoBase64 = photoBase64,
                                    monthlySalaryInr = monthlySalaryInr,
                                    departmentNote = departmentNote
                                )
                            },
                            onToggleEmployeeActive = viewModel::adminToggleStaffEmployeeActive,
                            onDeleteEmployee = viewModel::adminDeleteStaffEmployee,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(
                        route = ClokartRoutes.ADMIN_EMPLOYEE_DETAIL,
                        arguments = listOf(navArgument("empEmail") { type = NavType.StringType })
                    ) { entry ->
                        val decodedEmail = Uri.decode(entry.arguments?.getString("empEmail") ?: "")
                        AdminEmployeeDetailScreen(
                            employeeEmailParam = decodedEmail,
                            currentUserEmail = viewModel.currentUserEmail,
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            staffEmployeesState = staffDirectoryState,
                            adminSalaryPayoutsState = adminSalaryPayoutsState,
                            mySalaryPayoutsState = mySalaryPayoutsState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onSaveEmployee = { name, email, phone, role, active, upiId, photoBase64, monthlySalaryInr, departmentNote ->
                                viewModel.adminSaveStaffEmployee(
                                    name = name,
                                    email = email,
                                    phone = phone,
                                    role = role,
                                    active = active,
                                    upiId = upiId,
                                    photoBase64 = photoBase64,
                                    monthlySalaryInr = monthlySalaryInr,
                                    departmentNote = departmentNote
                                )
                            },
                            onRecordSalaryOrReceipt = viewModel::adminPayEmployeeSalary,
                            onConfirmSalaryReceipt = viewModel::employeeConfirmSalaryReceipt,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.ADMIN_SUPPLIERS) {
                        AdminSuppliersScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            suppliersState = suppliersState,
                            transactionsState = supplierTransactionsState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onSaveSupplier = viewModel::staffSaveSupplier,
                            onDeleteSupplier = viewModel::adminDeleteSupplier,
                            onRecordTransaction = viewModel::staffRecordSupplierTransaction,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.ADMIN_WAREHOUSES) {
                        AdminWarehousesScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            warehousesState = warehousesState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onSaveWarehouse = viewModel::staffSaveWarehouse,
                            onDeleteWarehouse = viewModel::adminDeleteWarehouse,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }

                    composable(ClokartRoutes.ADMIN_RIDERS) {
                        AdminRidersDirectoryScreen(
                            isFounder = viewModel.isFounderAccount,
                            isAuthorizedEmployee = isAuthorizedEmployee,
                            ordersState = adminOrdersState,
                            ridersState = adminDeliveryPartnersState,
                            riderRequestsState = adminDeliveryRequestsState,
                            activationOtps = adminActivationOtps,
                            codSettlementsState = staffCodSettlementsState,
                            lastGeneratedRiderOtp = lastGeneratedRiderOtp,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onOpenDeliveryApp = { navController.navigate(ClokartRoutes.DELIVERY_APP) },
                            onApproveRequest = viewModel::adminApproveRiderRequest,
                            onRejectRequest = viewModel::adminRejectRiderRequest,
                            onIssueDirectRiderInvite = viewModel::adminIssueDirectRiderInvite,
                            onToggleRiderActive = viewModel::adminToggleDeliveryPartnerActive,
                            onUpdateRiderCodLimit = viewModel::staffUpdateRiderCodLimit,
                            onDeleteRider = viewModel::adminDeleteDeliveryPartner,
                            onVerifyCodSettlement = viewModel::staffVerifyCodSettlement,
                            onDismissGeneratedRiderOtp = viewModel::clearLastGeneratedRiderOtp,
                            onShowStatus = viewModel::showStatusMessage
                        )
                    }
                }
            }
        }
    }
}
