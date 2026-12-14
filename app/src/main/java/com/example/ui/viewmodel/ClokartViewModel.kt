package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClokartRepository
import com.example.model.AdminSecurityConfig
import com.example.model.CartItem
import com.example.model.ClokartPromotions
import com.example.model.FOUNDER_EMAIL
import com.example.model.Order
import com.example.model.OrderLineItem
import com.example.model.OrderReturnType
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.StorePaymentSettings
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class ClokartViewModel(
    private val repository: ClokartRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isFounderAccount: Boolean =
        isEmailVerified && currentUserEmail.trim().equals(FOUNDER_EMAIL, ignoreCase = true)

    val personalReferralCode: String =
        ClokartPromotions.buildPersonalReferralCode(currentUserName, currentUserId)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow("clothes")
    val selectedCategoryId: StateFlow<String> = _selectedCategoryId.asStateFlow()

    private val _ceoVaultUnlocked = MutableStateFlow(false)
    val ceoVaultUnlocked: StateFlow<Boolean> = _ceoVaultUnlocked.asStateFlow()

    private val _adminSecurityConfig = MutableStateFlow<AdminSecurityConfig?>(null)
    val adminSecurityConfig: StateFlow<AdminSecurityConfig?> = _adminSecurityConfig.asStateFlow()

    private val _adminConfigLoaded = MutableStateFlow(false)
    val adminConfigLoaded: StateFlow<Boolean> = _adminConfigLoaded.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _lastPlacedOrderId = MutableStateFlow<String?>(null)
    val lastPlacedOrderId: StateFlow<String?> = _lastPlacedOrderId.asStateFlow()

    private val _appliedCouponCode = MutableStateFlow("")
    val appliedCouponCode: StateFlow<String> = _appliedCouponCode.asStateFlow()

    private val _recentlyViewedIds = MutableStateFlow<List<String>>(emptyList())
    val recentlyViewedIds: StateFlow<List<String>> = _recentlyViewedIds.asStateFlow()

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeActiveProducts()
            .asUiState("Failed to load Trivokart products")

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .asUiState("Failed to load customer profile")

    val cartState: StateFlow<UiState<List<CartItem>>> =
        repository.observeCart(currentUserId)
            .asUiState("Failed to load shopping cart")

    val wishlistIds: StateFlow<Set<String>> =
        repository.observeWishlistIds(currentUserId)
            .catch { emit(emptySet()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    val customerOrdersState: StateFlow<UiState<List<Order>>> =
        repository.observeCustomerOrders(currentUserId)
            .asUiState("Failed to load your orders")

    val merchantUpiSettings: StateFlow<StorePaymentSettings?> =
        repository.observeMerchantUpiSettings()
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val adminProductsState: StateFlow<UiState<List<Product>>> =
        _ceoVaultUnlocked
            .flatMapLatest { unlocked ->
                if (isFounderAccount && unlocked) {
                    repository.observeAllProductsForAdmin()
                        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load admin inventory")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminOrdersState: StateFlow<UiState<List<Order>>> =
        _ceoVaultUnlocked
            .flatMapLatest { unlocked ->
                if (isFounderAccount && unlocked) {
                    repository.observeAllOrdersForAdmin()
                        .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load store orders")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: String) {
        _selectedCategoryId.value = categoryId
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun clearLastPlacedOrder() {
        _lastPlacedOrderId.value = null
    }

    fun markProductViewed(productId: String) {
        if (productId.isBlank()) return
        val updated = (listOf(productId) + _recentlyViewedIds.value.filterNot { it == productId }).take(10)
        _recentlyViewedIds.value = updated
    }

    fun toggleWishlist(product: Product) {
        val currentlySaved = product.id in wishlistIds.value
        viewModelScope.launch {
            repository.toggleWishlist(currentUserId, product.id, currentlySaved)
                .onSuccess { saved ->
                    _statusBanner.value = if (saved) {
                        "Saved ${product.name} to Wishlist"
                    } else {
                        "Removed ${product.name} from Wishlist"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not update wishlist"
                }
        }
    }

    fun applyCoupon(rawCode: String, subtotalInr: Double) {
        val clean = rawCode.trim().uppercase()
        if (clean.isBlank()) {
            _appliedCouponCode.value = ""
            return
        }
        if (subtotalInr <= 0.0) {
            _appliedCouponCode.value = clean
            _statusBanner.value = "Coupon $clean selected! Add items to enjoy the discount."
            return
        }
        val pricing = ClokartPromotions.calculatePricing(subtotalInr, clean)
        if (pricing.appliedCouponCode.isNotBlank()) {
            _appliedCouponCode.value = pricing.appliedCouponCode
        }
        if (pricing.couponMessage.isNotBlank()) {
            _statusBanner.value = pricing.couponMessage
        }
    }

    fun clearCoupon() {
        _appliedCouponCode.value = ""
        _statusBanner.value = "Coupon removed"
    }

    fun loadAdminSecurityConfig() {
        if (!isFounderAccount) {
            _adminConfigLoaded.value = true
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.getAdminSecurityConfig()
                .onSuccess { cfg ->
                    _adminSecurityConfig.value = cfg
                    _adminConfigLoaded.value = true
                }
                .onFailure { err ->
                    _adminConfigLoaded.value = true
                    _statusBanner.value = err.message ?: "Unable to verify CEO security vault."
                }
            _isBusy.value = false
        }
    }

    fun setupOrUpdateCeoPassword(ceoEmail: String, password: String, confirmPassword: String) {
        if (!isFounderAccount) {
            _statusBanner.value = "Only Founder Tribhuvan Goyal can configure CEO security."
            return
        }
        if (password.length < 6) {
            _statusBanner.value = "Password must be at least 6 characters."
            return
        }
        if (password != confirmPassword) {
            _statusBanner.value = "Passwords do not match."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveAdminSecurityConfig(ceoEmail, password)
                .onSuccess { cfg ->
                    _adminSecurityConfig.value = cfg
                    _ceoVaultUnlocked.value = true
                    _statusBanner.value = "CEO Security Vault configured and unlocked."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to save CEO password."
                }
            _isBusy.value = false
        }
    }

    fun unlockCeoVault(enteredEmail: String, enteredPassword: String) {
        if (!isFounderAccount) {
            _statusBanner.value = "Access denied: signed-in Google account is not the Trivokart Founder."
            return
        }
        val cfg = _adminSecurityConfig.value
        if (cfg == null) {
            _statusBanner.value = "Please set your CEO Security Password first."
            return
        }
        if (repository.verifyAdminPasscode(enteredEmail, enteredPassword, cfg)) {
            _ceoVaultUnlocked.value = true
            _statusBanner.value = "Welcome, CEO $currentUserName!"
        } else {
            _statusBanner.value = "Incorrect CEO security email or password."
        }
    }

    fun lockCeoVault() {
        _ceoVaultUnlocked.value = false
    }

    fun addToCart(
        product: Product,
        quantity: Long,
        selectedSize: String,
        selectedColor: String,
        selectedDesign: String,
        onAdded: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val item = CartItem(
                productId = product.id,
                productName = product.name,
                categoryId = product.categoryId,
                priceInr = product.priceInr,
                quantity = quantity.coerceIn(1L, 99L),
                selectedSize = selectedSize,
                selectedColor = selectedColor,
                selectedDesign = selectedDesign,
                imageKey = product.imageKey.ifBlank { product.categoryId }
            )
            repository.addToCart(currentUserId, item)
                .onSuccess {
                    _statusBanner.value = "${product.name} added to cart"
                    onAdded()
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not add item to cart"
                }
            _isBusy.value = false
        }
    }

    fun updateCartQuantity(cartItemId: String, newQty: Long) {
        viewModelScope.launch {
            repository.updateCartQuantity(currentUserId, cartItemId, newQty)
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update cart" }
        }
    }

    fun removeCartItem(cartItemId: String) {
        viewModelScope.launch {
            repository.removeCartItem(currentUserId, cartItemId)
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove item" }
        }
    }

    fun saveCustomerProfile(profile: UserProfile, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveUserProfile(
                profile.copy(
                    userId = currentUserId,
                    email = profile.email.ifBlank { currentUserEmail }
                )
            )
                .onSuccess {
                    _statusBanner.value = "Profile and delivery address saved"
                    onSaved()
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to save profile"
                }
            _isBusy.value = false
        }
    }

    fun placeOrder(
        profile: UserProfile,
        cartItems: List<CartItem>,
        paymentMethod: PaymentMethod,
        onlineChannel: String,
        upiTxnRef: String = "",
        upiPaidDirectly: Boolean = false,
        onOrderCreated: (String) -> Unit
    ) {
        if (cartItems.isEmpty()) {
            _statusBanner.value = "Your cart is empty."
            return
        }
        if (!profile.hasCompleteAddress()) {
            _statusBanner.value = "Please enter your name, phone number, address, city, and pincode."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            // Persist latest address first
            repository.saveUserProfile(
                profile.copy(
                    userId = currentUserId,
                    email = profile.email.ifBlank { currentUserEmail }
                )
            )

            val subtotal = cartItems.sumOf { it.priceInr * it.quantity }
            val pricing = ClokartPromotions.calculatePricing(subtotal, _appliedCouponCode.value)
            val isOnline = paymentMethod == PaymentMethod.ONLINE
            val cleanUtr = upiTxnRef.trim().take(80)
            val paymentStatus = when {
                !isOnline -> "PENDING_COD"
                upiPaidDirectly -> "PAID"
                else -> "UPI_VERIFY_PENDING"
            }
            val paymentRef = if (isOnline) {
                if (cleanUtr.isNotBlank()) {
                    "UTR-$cleanUtr"
                } else {
                    "TRV-${onlineChannel.uppercase().take(4)}-${UUID.randomUUID().toString().take(6).uppercase()}"
                }
            } else {
                "COD-PAY-ON-DELIVERY"
            }

            val order = Order(
                userId = currentUserId,
                customerName = profile.fullName.trim(),
                customerPhone = profile.phone.trim(),
                shippingAddress = profile.formattedAddress(),
                paymentMethod = paymentMethod.name,
                paymentStatus = paymentStatus,
                paymentRef = paymentRef,
                upiTxnRef = cleanUtr,
                subtotalInr = pricing.subtotalInr,
                deliveryFeeInr = pricing.deliveryFeeInr,
                discountInr = pricing.discountInr,
                couponCode = pricing.appliedCouponCode,
                totalInr = pricing.totalInr,
                status = OrderStatus.PLACED.name,
                trackingNote = if (paymentStatus == "UPI_VERIFY_PENDING") {
                    "Order placed! UPI payment reference submitted for CEO verification."
                } else {
                    "Order placed! Waiting for Trivokart warehouse packing."
                },
                items = cartItems.take(30).map {
                    OrderLineItem(
                        productId = it.productId,
                        productName = it.productName,
                        priceInr = it.priceInr,
                        quantity = it.quantity,
                        selectedSize = it.selectedSize,
                        selectedColor = it.selectedColor,
                        selectedDesign = it.selectedDesign
                    )
                }
            )

            repository.placeOrder(currentUserId, order, cartItems.map { it.id })
                .onSuccess { orderId ->
                    _appliedCouponCode.value = ""
                    _lastPlacedOrderId.value = orderId
                    _statusBanner.value = "Order placed & stock reserved!"
                    onOrderCreated(orderId)
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to place order"
                }
            _isBusy.value = false
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.cancelCustomerOrder(orderId)
                .onSuccess { _statusBanner.value = "Order cancelled." }
                .onFailure { err -> _statusBanner.value = err.message ?: "Unable to cancel order" }
            _isBusy.value = false
        }
    }

    fun requestReturnOrReplacement(orderId: String, returnType: OrderReturnType, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.requestOrderReturnOrReplacement(orderId, returnType, reason)
                .onSuccess {
                    _statusBanner.value = "${returnType.label} request submitted to CEO Tribhuvan Goyal!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not submit return/replacement request"
                }
            _isBusy.value = false
        }
    }

    fun adminSaveProduct(product: Product, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveProduct(product)
                .onSuccess {
                    _statusBanner.value = if (product.id.isBlank()) {
                        "Product added to Trivokart inventory!"
                    } else {
                        "Product updated!"
                    }
                    onSaved()
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to save product"
                }
            _isBusy.value = false
        }
    }

    fun adminDeleteProduct(product: Product) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteProduct(product.id)
                .onSuccess { _statusBanner.value = "Removed ${product.name} from inventory." }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to delete product" }
            _isBusy.value = false
        }
    }

    fun adminSeedStarterCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedStarterCatalog()
                .onSuccess { count ->
                    _statusBanner.value = "Loaded $count starter products across all 10 categories!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to populate catalog"
                }
            _isBusy.value = false
        }
    }

    fun adminUpdateOrderStatus(order: Order, newStatus: OrderStatus, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val updatedPayment = if (newStatus == OrderStatus.DELIVERED && order.paymentMethod == PaymentMethod.COD.name) {
                "PAID"
            } else {
                null
            }
            repository.updateOrderStatus(order.id, newStatus, note, updatedPayment)
                .onSuccess { _statusBanner.value = "Order updated to ${newStatus.label}" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update order status" }
            _isBusy.value = false
        }
    }

    fun adminConfirmUpiPayment(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateOrderStatus(
                orderId = order.id,
                newStatus = OrderStatus.fromRaw(order.status),
                trackingNote = "UPI payment verified by CEO • ${order.trackingNote}".take(250),
                paymentStatus = "PAID"
            )
                .onSuccess { _statusBanner.value = "UPI payment confirmed as PAID!" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to verify UPI payment" }
            _isBusy.value = false
        }
    }

    fun adminHandleReturn(order: Order, action: String) {
        viewModelScope.launch {
            _isBusy.value = true
            when (action) {
                "APPROVE" -> {
                    repository.updateOrderStatus(
                        orderId = order.id,
                        newStatus = OrderStatus.RETURN_APPROVED,
                        trackingNote = "Return/Replacement approved by CEO. Pickup scheduled."
                    )
                        .onSuccess { _statusBanner.value = "Approved & pickup scheduled" }
                        .onFailure { err -> _statusBanner.value = err.message ?: "Update failed" }
                }
                "COMPLETE_RESTOCK" -> {
                    val note = if (order.returnType == OrderReturnType.REPLACEMENT.name) {
                        "Replacement delivered & original item restocked"
                    } else {
                        "Return picked up, stock restored & refund settled"
                    }
                    repository.completeReturnAndRestock(order, note)
                        .onSuccess { _statusBanner.value = "Return/Replacement settled & stock restored!" }
                        .onFailure { err -> _statusBanner.value = err.message ?: "Restock failed" }
                }
                "REJECT" -> {
                    repository.updateOrderStatus(
                        orderId = order.id,
                        newStatus = OrderStatus.RETURN_REJECTED,
                        trackingNote = "Return/Replacement request reviewed and declined by Trivokart support."
                    )
                        .onSuccess { _statusBanner.value = "Request marked declined" }
                        .onFailure { err -> _statusBanner.value = err.message ?: "Update failed" }
                }
            }
            _isBusy.value = false
        }
    }

    fun adminRestockCancelledOrder(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminCancelAndRestockOrder(order)
                .onSuccess { _statusBanner.value = "Cancelled items added back to stock!" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Could not restock items" }
            _isBusy.value = false
        }
    }

    fun adminSaveMerchantUpiSettings(upiId: String, payeeName: String, merchantNote: String) {
        if (!isFounderAccount) {
            _statusBanner.value = "Only Founder Tribhuvan Goyal can configure UPI ID."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveMerchantUpiSettings(upiId, payeeName, merchantNote)
                .onSuccess { _statusBanner.value = "Official Trivokart UPI ID saved live!" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save UPI ID" }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error -> emit(unwrapStreamError(error, fallbackError)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun <T> unwrapStreamError(error: Throwable, fallback: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error", rootError)
        return UiState.Error(rootError.message ?: fallback)
    }

    private companion object {
        const val TAG = "ClokartVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
