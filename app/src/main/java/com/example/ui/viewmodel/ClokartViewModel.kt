package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClokartRepository
import com.example.model.AdminActivityLog
import com.example.model.AdminSecurityConfig
import com.example.model.CartItem
import com.example.model.CategorySetting
import com.example.model.CeoSecretEntry
import com.example.model.ClokartCourierCatalog
import com.example.model.ClokartPromotions
import com.example.model.CodPaymentMode
import com.example.model.CodSettlement
import com.example.model.CustomerPaymentRecord
import com.example.model.DecryptedCeoSecret
import com.example.model.DeliveryPartner
import com.example.model.DeliveryPartnerRequest
import com.example.model.FOUNDER_EMAIL
import com.example.model.Order
import com.example.model.OrderLineItem
import com.example.model.OrderReturnType
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.RefundStatus
import com.example.model.RiderOtpDispatchInfo
import com.example.model.SalaryEntryType
import com.example.model.SalaryPaymentMode
import com.example.model.SalaryPayout
import com.example.model.StaffEmployee
import com.example.model.StaffRole
import com.example.model.StorePaymentSettings
import com.example.model.Supplier
import com.example.model.SupplierPaymentMode
import com.example.model.SupplierTransaction
import com.example.model.SupplierTransactionType
import com.example.model.UserProfile
import com.example.model.VaultEntryCategory
import com.example.model.WarehouseHub
import com.example.security.AdminSecurityHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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

    private val _vaultFreshVerifiedAtMs = MutableStateFlow(0L)
    val vaultFreshVerifiedAtMs: StateFlow<Long> = _vaultFreshVerifiedAtMs.asStateFlow()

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

    private val _lastGeneratedRiderOtp = MutableStateFlow<RiderOtpDispatchInfo?>(null)
    val lastGeneratedRiderOtp: StateFlow<RiderOtpDispatchInfo?> = _lastGeneratedRiderOtp.asStateFlow()

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeActiveProducts()
            .asUiState("Failed to load Trivokart products")

    val categorySettingsState: StateFlow<List<CategorySetting>> =
        repository.observeCategorySettings()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val categoryImagesMap: StateFlow<Map<String, String>> =
        categorySettingsState
            .map { list ->
                list.filter { it.imageBase64.isNotBlank() }
                    .associate { it.categoryId to it.imageBase64 }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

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

    val customerPaymentHistoryState: StateFlow<UiState<List<CustomerPaymentRecord>>> =
        combine(
            repository.observeCustomerPaymentHistory(currentUserId).catch { emit(emptyList()) },
            customerOrdersState
        ) { ledgerRecords, ordersState ->
            when (ordersState) {
                is UiState.Loading -> if (ledgerRecords.isNotEmpty()) {
                    UiState.Success(ledgerRecords)
                } else {
                    UiState.Loading
                }
                is UiState.Error -> if (ledgerRecords.isNotEmpty()) {
                    UiState.Success(ledgerRecords)
                } else {
                    UiState.Error(ordersState.message)
                }
                is UiState.Success -> {
                    val orderById = ordersState.data.associateBy { it.id }
                    val merged = linkedMapOf<String, CustomerPaymentRecord>()

                    ledgerRecords.forEach { rec ->
                        val liveOrder = orderById[rec.orderId]
                        if (liveOrder != null) {
                            merged[rec.orderId] = rec.copy(
                                paymentStatus = liveOrder.paymentStatus,
                                orderStatus = liveOrder.status,
                                cancelReason = rec.cancelReason.ifBlank { liveOrder.cancelReason },
                                refundStatus = liveOrder.refundStatus.ifBlank { rec.refundStatus },
                                refundAmountInr = if (liveOrder.refundAmountInr > 0.0) liveOrder.refundAmountInr else rec.refundAmountInr,
                                refundUpiId = liveOrder.refundUpiId.ifBlank { rec.refundUpiId },
                                refundTxnRef = liveOrder.refundTxnRef.ifBlank { rec.refundTxnRef },
                                refundNote = liveOrder.refundNote.ifBlank { rec.refundNote }
                            )
                        } else {
                            merged[rec.orderId] = rec
                        }
                    }

                    ordersState.data.forEach { order ->
                        if (order.id !in merged) {
                            val firstItem = order.items.firstOrNull()?.productName.orEmpty().ifBlank { "Trivokart Order" }
                            val extra = (order.items.size - 1).coerceAtLeast(0)
                            val title = if (extra > 0) "$firstItem + $extra more" else firstItem
                            merged[order.id] = CustomerPaymentRecord(
                                id = order.id,
                                userId = order.userId,
                                orderId = order.id,
                                orderShortId = order.id.takeLast(6).uppercase(),
                                title = title,
                                paymentMethod = order.paymentMethod,
                                paymentStatus = order.paymentStatus,
                                paymentChannel = order.paymentChannel.ifBlank {
                                    if (order.paymentMethod == PaymentMethod.ONLINE.name) "UPI App" else "Cash on Delivery"
                                },
                                merchantUpiId = order.merchantUpiId,
                                upiTxnRef = order.upiTxnRef,
                                paymentRef = order.paymentRef,
                                amountInr = order.totalInr,
                                orderStatus = order.status,
                                cancelReason = order.cancelReason,
                                refundStatus = order.refundStatus.ifBlank { RefundStatus.NONE.name },
                                refundAmountInr = order.refundAmountInr,
                                refundUpiId = order.refundUpiId,
                                refundTxnRef = order.refundTxnRef,
                                refundNote = order.refundNote,
                                createdAt = order.createdAt,
                                updatedAt = order.updatedAt
                            )
                        }
                    }

                    UiState.Success(
                        merged.values.sortedByDescending {
                            it.createdAt?.seconds ?: 0L
                        }
                    )
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val customerDeliveryOtps: StateFlow<Map<String, String>> =
        repository.observeCustomerDeliveryOtps(currentUserId)
            .catch { emit(emptyMap()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

    val myRiderProfile: StateFlow<DeliveryPartner?> =
        if (isEmailVerified && currentUserEmail.isNotBlank()) {
            repository.observeMyDeliveryPartnerProfile(currentUserEmail)
                .catch { emit(null) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = null
                )
        } else {
            MutableStateFlow<DeliveryPartner?>(null).asStateFlow()
        }

    val myDeliveryRequest: StateFlow<DeliveryPartnerRequest?> =
        if (isEmailVerified && currentUserEmail.isNotBlank()) {
            repository.observeMyDeliveryRequest(currentUserEmail)
                .catch { emit(null) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = null
                )
        } else {
            MutableStateFlow<DeliveryPartnerRequest?>(null).asStateFlow()
        }

    val myStaffProfile: StateFlow<StaffEmployee?> =
        if (isEmailVerified && currentUserEmail.isNotBlank() && !isFounderAccount) {
            repository.observeMyStaffEmployeeProfile(currentUserEmail)
                .catch { emit(null) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = null
                )
        } else {
            MutableStateFlow<StaffEmployee?>(null).asStateFlow()
        }

    val isAuthorizedEmployee: StateFlow<Boolean> =
        myStaffProfile
            .map { it != null && it.active }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = false
            )

    val canOperateFleet: StateFlow<Boolean> =
        combine(_ceoVaultUnlocked, isAuthorizedEmployee) { unlocked, empActive ->
            (isFounderAccount && unlocked) || empActive
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false
        )

    val riderAssignedOrdersState: StateFlow<UiState<List<Order>>> =
        myRiderProfile
            .flatMapLatest { rider ->
                when {
                    rider != null && rider.active -> {
                        repository.observeRiderAssignedOrders(currentUserEmail)
                            .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                            .catch { error -> emit(unwrapStreamError(error, "Failed to load your assigned deliveries")) }
                    }
                    isFounderAccount -> {
                        repository.observeAllOrdersForAdmin()
                            .map<List<Order>, UiState<List<Order>>> { allOrders ->
                                UiState.Success(
                                    allOrders.filter {
                                        it.assignedRiderEmail.isNotBlank() ||
                                            it.courierPartner.equals("Trivokart Delivery", ignoreCase = true)
                                    }
                                )
                            }
                            .catch { error -> emit(unwrapStreamError(error, "Failed to load fleet deliveries")) }
                    }
                    else -> flowOf(UiState.Success(emptyList()))
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val riderCodSettlementsState: StateFlow<List<CodSettlement>> =
        myRiderProfile
            .flatMapLatest { rider ->
                if (rider != null && rider.active && currentUserEmail.isNotBlank()) {
                    repository.observeRiderCodSettlements(currentUserEmail)
                        .catch { emit(emptyList()) }
                } else {
                    flowOf(emptyList())
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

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
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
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

    val adminDeliveryPartnersState: StateFlow<UiState<List<DeliveryPartner>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeAllDeliveryPartners()
                        .map<List<DeliveryPartner>, UiState<List<DeliveryPartner>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load delivery fleet")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminDeliveryRequestsState: StateFlow<UiState<List<DeliveryPartnerRequest>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeAllDeliveryRequestsForAdmin()
                        .map<List<DeliveryPartnerRequest>, UiState<List<DeliveryPartnerRequest>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load rider requests")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminActivationOtps: StateFlow<Map<String, String>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeAllActivationOtpsForAdmin()
                        .catch { emit(emptyMap()) }
                } else {
                    flowOf(emptyMap())
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

    val staffCodSettlementsState: StateFlow<UiState<List<CodSettlement>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeAllCodSettlements()
                        .map<List<CodSettlement>, UiState<List<CodSettlement>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load COD settlements")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminStaffEmployeesState: StateFlow<UiState<List<StaffEmployee>>> =
        _ceoVaultUnlocked
            .flatMapLatest { unlocked ->
                if (isFounderAccount && unlocked) {
                    repository.observeAllStaffEmployees()
                        .map<List<StaffEmployee>, UiState<List<StaffEmployee>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load authorized staff")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val staffDirectoryState: StateFlow<UiState<List<StaffEmployee>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeAllStaffEmployees()
                        .map<List<StaffEmployee>, UiState<List<StaffEmployee>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load office team directory")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    // Strictly Separate Staff-Only Customer Directory (zero customer access)
    val staffCustomersState: StateFlow<UiState<List<UserProfile>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeAllCustomersForStaff()
                        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load customer directory")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    // Warehouse Pickup Hubs (CEO/Staff + Approved Riders ONLY; NEVER exposed to customers)
    val warehousesState: StateFlow<UiState<List<WarehouseHub>>> =
        combine(canOperateFleet, myRiderProfile) { staffAllowed, rider ->
            staffAllowed || (rider != null && rider.active)
        }
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeWarehouses()
                        .map<List<WarehouseHub>, UiState<List<WarehouseHub>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load warehouse hubs")) }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    // Suppliers & Supplier Bills/Payments/Receipts Ledger (strictly CEO & active staff ONLY)
    val suppliersState: StateFlow<UiState<List<Supplier>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeSuppliers()
                        .map<List<Supplier>, UiState<List<Supplier>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load suppliers")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val supplierTransactionsState: StateFlow<UiState<List<SupplierTransaction>>> =
        canOperateFleet
            .flatMapLatest { allowed ->
                if (allowed) {
                    repository.observeSupplierTransactions()
                        .map<List<SupplierTransaction>, UiState<List<SupplierTransaction>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load supplier payments")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    // Strictly Separate CEO Employee Salary Payout History (zero customer access)
    val adminSalaryPayoutsState: StateFlow<UiState<List<SalaryPayout>>> =
        _ceoVaultUnlocked
            .flatMapLatest { unlocked ->
                if (isFounderAccount && unlocked) {
                    repository.observeAllSalaryPayouts()
                        .map<List<SalaryPayout>, UiState<List<SalaryPayout>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load employee salary history")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    // Strictly Separate Logged-In Employee's Own Salary History
    val mySalaryPayoutsState: StateFlow<UiState<List<SalaryPayout>>> =
        myStaffProfile
            .flatMapLatest { staff ->
                if (staff != null && staff.active && isEmailVerified && currentUserEmail.isNotBlank()) {
                    repository.observeMySalaryPayouts(currentUserEmail)
                        .map<List<SalaryPayout>, UiState<List<SalaryPayout>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load your salary payouts")) }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val ceoSecretVaultState: StateFlow<UiState<List<DecryptedCeoSecret>>> =
        combine(_ceoVaultUnlocked, _adminSecurityConfig) { unlocked, cfg -> unlocked to cfg }
            .flatMapLatest { (unlocked, cfg) ->
                if (isFounderAccount && unlocked) {
                    val keyHex = cfg?.lockerKeyHex.orEmpty()
                    repository.observeCeoSecretEntries()
                        .map<List<CeoSecretEntry>, UiState<List<DecryptedCeoSecret>>> { entries ->
                            val decrypted = entries.map { entry ->
                                val plain = if (keyHex.length == 64) {
                                    AdminSecurityHelper.decryptVaultSecret(keyHex, entry.cipherSecret, entry.ivHex)
                                } else null
                                DecryptedCeoSecret(
                                    entry = entry,
                                    plainSecret = plain ?: "",
                                    decryptedOk = plain != null
                                )
                            }
                            UiState.Success(decrypted)
                        }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load CEO Secret Vault")) }
                } else {
                    flowOf(UiState.Loading)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminLogsState: StateFlow<UiState<List<AdminActivityLog>>> =
        _ceoVaultUnlocked
            .flatMapLatest { unlocked ->
                if (isFounderAccount && unlocked) {
                    repository.observeAdminLogs()
                        .map<List<AdminActivityLog>, UiState<List<AdminActivityLog>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapStreamError(error, "Failed to load audit logs")) }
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

    fun clearLastGeneratedRiderOtp() {
        _lastGeneratedRiderOtp.value = null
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
        val validationError = AdminSecurityHelper.validateStrongPassword(password)
        if (validationError != null) {
            _statusBanner.value = validationError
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
                    _vaultFreshVerifiedAtMs.value = System.currentTimeMillis()
                    repository.recordAdminLog(
                        actionType = "VAULT_PASSWORD_UPDATE",
                        targetId = "security",
                        summary = "CEO Master Security Password updated with PBKDF2-SHA256"
                    )
                    _statusBanner.value = "CEO Security Vault protected (PBKDF2) & unlocked."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to save CEO password."
                }
            _isBusy.value = false
        }
    }

    fun unlockCeoVault(enteredEmail: String, enteredPassword: String, totpCode: String = "") {
        if (!isFounderAccount) {
            _statusBanner.value = "Access denied: signed-in Google account is not the Trivokart Founder."
            return
        }
        val cfg = _adminSecurityConfig.value
        if (cfg == null) {
            _statusBanner.value = "Please set your CEO Security Password first."
            return
        }
        val nowMs = System.currentTimeMillis()
        if (cfg.lockedUntilEpochMs > nowMs) {
            val minsLeft = ((cfg.lockedUntilEpochMs - nowMs) / 60_000L).coerceAtLeast(1L)
            _statusBanner.value = "Vault temporarily locked due to failed attempts. Try again in $minsLeft min or use 1-Tap Google Re-Auth."
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val passwordOk = repository.verifyAdminPasscode(enteredEmail, enteredPassword, cfg)
            if (!passwordOk) {
                val updated = repository.recordVaultFailedAttempt(cfg)
                _adminSecurityConfig.value = updated
                repository.recordAdminLog(
                    actionType = "VAULT_UNLOCK_FAILED",
                    targetId = "security",
                    summary = "Failed CEO Vault password attempt (${updated.failedAttempts}/${AdminSecurityHelper.MAX_FAILED_ATTEMPTS})"
                )
                val remaining = (AdminSecurityHelper.MAX_FAILED_ATTEMPTS - updated.failedAttempts).coerceAtLeast(0L)
                _statusBanner.value = if (remaining == 0L) {
                    "Too many wrong attempts. Vault locked for 15 minutes."
                } else {
                    "Incorrect email or password ($remaining attempts left before 15m lock)."
                }
                _isBusy.value = false
                return@launch
            }

            if (cfg.twoFactorEnabled && !AdminSecurityHelper.verifyTotpCode(cfg.totpSecretBase32, totpCode)) {
                val updated = repository.recordVaultFailedAttempt(cfg)
                _adminSecurityConfig.value = updated
                repository.recordAdminLog(
                    actionType = "VAULT_2FA_FAILED",
                    targetId = "security",
                    summary = "Failed 6-digit 2FA verification (${updated.failedAttempts}/${AdminSecurityHelper.MAX_FAILED_ATTEMPTS})"
                )
                _statusBanner.value = "Invalid 6-digit 2FA Authenticator code."
                _isBusy.value = false
                return@launch
            }

            var upgradedCfg = repository.resetVaultLockoutAndUpgradeIfNeeded(cfg, enteredPassword)
            if (upgradedCfg.lockerKeyHex.length != 64) {
                repository.ensureVaultLockerKey(upgradedCfg).onSuccess { keyHex ->
                    upgradedCfg = upgradedCfg.copy(lockerKeyHex = keyHex)
                }
            }
            _adminSecurityConfig.value = upgradedCfg
            _ceoVaultUnlocked.value = true
            _vaultFreshVerifiedAtMs.value = System.currentTimeMillis()
            repository.recordAdminLog(
                actionType = "VAULT_UNLOCK",
                targetId = "security",
                summary = "CEO unlocked console via Master Password${if (cfg.twoFactorEnabled) " + 2FA" else ""}"
            )
            _statusBanner.value = "Welcome, CEO $currentUserName!"
            _isBusy.value = false
        }
    }

    fun unlockCeoVaultFast(methodLabel: String, totpCode: String = "") {
        if (!isFounderAccount) {
            _statusBanner.value = "Access denied: signed-in Google account is not the Trivokart Founder."
            return
        }
        val cfg = _adminSecurityConfig.value
        if (cfg == null) {
            _statusBanner.value = "Create your CEO Master Password once first."
            return
        }
        // 1-Tap Google Re-Auth bypasses password lockout for the verified Founder; Biometric respects lockout if 2FA also fails
        if (methodLabel != "Google Re-Auth" && cfg.lockedUntilEpochMs > System.currentTimeMillis()) {
            val minsLeft = ((cfg.lockedUntilEpochMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
            _statusBanner.value = "Locked for $minsLeft min. Tap '1-Tap Google Re-Auth' below to prove ownership."
            return
        }
        if (cfg.twoFactorEnabled && methodLabel != "Google Re-Auth" &&
            !AdminSecurityHelper.verifyTotpCode(cfg.totpSecretBase32, totpCode)
        ) {
            _statusBanner.value = "Enter your 6-digit 2FA code above, then tap Fingerprint Unlock."
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            var resetCfg = repository.resetVaultLockoutAndUpgradeIfNeeded(cfg)
            if (resetCfg.lockerKeyHex.length != 64) {
                repository.ensureVaultLockerKey(resetCfg).onSuccess { keyHex ->
                    resetCfg = resetCfg.copy(lockerKeyHex = keyHex)
                }
            }
            _adminSecurityConfig.value = resetCfg
            _ceoVaultUnlocked.value = true
            _vaultFreshVerifiedAtMs.value = System.currentTimeMillis()
            repository.recordAdminLog(
                actionType = "VAULT_FAST_UNLOCK",
                targetId = "security",
                summary = "Founder unlocked console via $methodLabel"
            )
            _statusBanner.value = "Fast unlocked via $methodLabel!"
            _isBusy.value = false
        }
    }

    fun markVaultFreshVerified(methodLabel: String) {
        _vaultFreshVerifiedAtMs.value = System.currentTimeMillis()
        viewModelScope.launch {
            repository.recordAdminLog(
                actionType = "VAULT_FRESH_VERIFY",
                targetId = "security",
                summary = "Vault fresh verification completed ($methodLabel)"
            )
        }
        _statusBanner.value = "Vault freshly verified via $methodLabel (valid 5 min)"
    }

    fun verifyVaultWithTotpCode(code: String) {
        val cfg = _adminSecurityConfig.value ?: return
        if (!cfg.twoFactorEnabled || cfg.totpSecretBase32.isBlank()) {
            _statusBanner.value = "2FA is not enabled yet. Use Fingerprint or Google Re-Auth."
            return
        }
        if (AdminSecurityHelper.verifyTotpCode(cfg.totpSecretBase32, code)) {
            markVaultFreshVerified("2FA Authenticator")
        } else {
            _statusBanner.value = "Invalid 6-digit 2FA code."
        }
    }

    fun enableTwoFactor(secretBase32: String, verificationCode: String) {
        if (!isFounderAccount) return
        if (!AdminSecurityHelper.verifyTotpCode(secretBase32, verificationCode)) {
            _statusBanner.value = "Enter a valid 6-digit code from your Authenticator app to confirm 2FA."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateTwoFactorSettings(enabled = true, totpSecretBase32 = secretBase32)
                .onSuccess {
                    _adminSecurityConfig.value = _adminSecurityConfig.value?.copy(
                        twoFactorEnabled = true,
                        totpSecretBase32 = secretBase32
                    )
                    _vaultFreshVerifiedAtMs.value = System.currentTimeMillis()
                    repository.recordAdminLog(
                        actionType = "ENABLE_2FA",
                        targetId = "security",
                        summary = "Founder enabled RFC 6238 TOTP 2FA protection"
                    )
                    _statusBanner.value = "2FA Authenticator enabled for CEO Console & Vault!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to enable 2FA"
                }
            _isBusy.value = false
        }
    }

    fun disableTwoFactor(verificationCode: String, forceViaFreshVerification: Boolean = false) {
        if (!isFounderAccount) return
        val cfg = _adminSecurityConfig.value ?: return
        if (!forceViaFreshVerification &&
            !AdminSecurityHelper.verifyTotpCode(cfg.totpSecretBase32, verificationCode)
        ) {
            _statusBanner.value = "Enter your current 6-digit 2FA code (or use fresh Biometric/Google) to turn off 2FA."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateTwoFactorSettings(enabled = false, totpSecretBase32 = "")
                .onSuccess {
                    _adminSecurityConfig.value = cfg.copy(twoFactorEnabled = false, totpSecretBase32 = "")
                    repository.recordAdminLog(
                        actionType = "DISABLE_2FA",
                        targetId = "security",
                        summary = "Founder turned off TOTP 2FA"
                    )
                    _statusBanner.value = "2FA disabled."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to update 2FA"
                }
            _isBusy.value = false
        }
    }

    fun toggleBiometricQuick(enabled: Boolean) {
        if (!isFounderAccount) return
        val cfg = _adminSecurityConfig.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateBiometricQuickEnabled(enabled)
                .onSuccess {
                    _adminSecurityConfig.value = cfg.copy(biometricQuickEnabled = enabled)
                    repository.recordAdminLog(
                        actionType = "TOGGLE_BIOMETRIC",
                        targetId = "security",
                        summary = "Founder ${if (enabled) "enabled" else "disabled"} 1-Tap Biometric unlock"
                    )
                    _statusBanner.value = if (enabled) "Fingerprint Easy Unlock enabled." else "Fingerprint Easy Unlock turned off."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not update biometric setting"
                }
            _isBusy.value = false
        }
    }

    fun lockCeoVault() {
        _ceoVaultUnlocked.value = false
        _vaultFreshVerifiedAtMs.value = 0L
    }

    fun adminSaveCeoSecretEntry(
        existingId: String = "",
        title: String,
        category: VaultEntryCategory,
        usernameOrId: String,
        plainSecret: String,
        portalUrl: String,
        notes: String
    ) {
        if (!isFounderAccount || !_ceoVaultUnlocked.value) {
            _statusBanner.value = "Only Founder Tribhuvan Goyal with an unlocked Vault can save security secrets."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val keyResult = repository.ensureVaultLockerKey(_adminSecurityConfig.value)
            val keyHex = keyResult.getOrNull()
            if (keyHex.isNullOrBlank()) {
                _statusBanner.value = keyResult.exceptionOrNull()?.message ?: "Could not initialize vault encryption key."
                _isBusy.value = false
                return@launch
            }
            if (_adminSecurityConfig.value?.lockerKeyHex != keyHex) {
                _adminSecurityConfig.value = _adminSecurityConfig.value?.copy(lockerKeyHex = keyHex)
            }
            repository.saveCeoSecretEntry(
                existingId = existingId,
                lockerKeyHex = keyHex,
                title = title,
                category = category,
                usernameOrId = usernameOrId,
                plainSecret = plainSecret,
                portalUrl = portalUrl,
                notes = notes
            )
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = if (existingId.isBlank()) "VAULT_SECRET_ADDED" else "VAULT_SECRET_UPDATED",
                        targetId = title.trim().take(60),
                        summary = "${if (existingId.isBlank()) "Added" else "Updated"} vault credential: ${title.trim().take(80)}"
                    )
                    _statusBanner.value = "${title.trim()} encrypted & saved in CEO Vault!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to save encrypted credential"
                }
            _isBusy.value = false
        }
    }

    fun adminDeleteCeoSecretEntry(entry: CeoSecretEntry) {
        if (!isFounderAccount || !_ceoVaultUnlocked.value) return
        if (entry.systemKey == CeoSecretEntry.SYSTEM_KEY_MASTER_PASSWORD) {
            _statusBanner.value = "Use 'Change Master Password' to update your Vault Master Password."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCeoSecretEntry(entry.id)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "VAULT_SECRET_DELETED",
                        targetId = entry.id,
                        summary = "Removed vault credential: ${entry.title.take(80)}"
                    )
                    _statusBanner.value = "Removed ${entry.title} from CEO Vault."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not remove entry"
                }
            _isBusy.value = false
        }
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
        if (cartItems.size > 6) {
            _statusBanner.value = "Max 6 distinct items allowed per checkout for server-side price verification."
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
            val cleanUtr = upiTxnRef.trim()
                .replace(Regex("[^a-zA-Z0-9\\-_]"), "")
                .take(80)
            // Online UPI always enters UPI_VERIFY_PENDING until CEO confirms receipt (never client-trusted PAID)
            val paymentStatus = if (isOnline) "UPI_VERIFY_PENDING" else "PENDING_COD"
            val effectiveUpiRef = if (isOnline) {
                if (cleanUtr.length >= 6) cleanUtr else "TRV${System.currentTimeMillis()}"
            } else {
                ""
            }
            val paymentRef = if (isOnline) "UTR-${effectiveUpiRef.take(76)}" else "COD-PAY-ON-DELIVERY"

            val channelLabel = if (isOnline) {
                onlineChannel.trim().ifBlank { "UPI App" }.take(40)
            } else {
                "Cash on Delivery"
            }
            val merchantUpiSnapshot = if (isOnline) {
                merchantUpiSettings.value?.upiId?.trim().orEmpty()
            } else ""

            val order = Order(
                userId = currentUserId,
                customerName = profile.fullName.trim(),
                customerPhone = profile.phone.trim(),
                shippingAddress = profile.formattedAddress(),
                paymentMethod = paymentMethod.name,
                paymentStatus = paymentStatus,
                paymentRef = paymentRef,
                upiTxnRef = effectiveUpiRef,
                merchantUpiId = merchantUpiSnapshot,
                paymentChannel = channelLabel,
                subtotalInr = pricing.subtotalInr,
                deliveryFeeInr = pricing.deliveryFeeInr,
                discountInr = pricing.discountInr,
                couponCode = pricing.appliedCouponCode,
                totalInr = pricing.totalInr,
                status = OrderStatus.PLACED.name,
                trackingNote = if (isOnline) {
                    "Order placed! UPI ref ($effectiveUpiRef) submitted for verification."
                } else {
                    "Order placed! Waiting for Trivokart warehouse packing."
                },
                items = cartItems.take(6).map {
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
                    _statusBanner.value = "Order placed & recorded in Payment History!"
                    onOrderCreated(orderId)
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to place order"
                }
            _isBusy.value = false
        }
    }

    fun cancelOrder(
        order: Order,
        cancelReason: String = "Cancelled by customer",
        refundUpiId: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.cancelCustomerOrder(order, cancelReason, refundUpiId)
                .onSuccess {
                    _statusBanner.value = if (order.paymentMethod == PaymentMethod.ONLINE.name && refundUpiId.isNotBlank()) {
                        "Order cancelled & refund request sent for ₹${order.totalInr.toInt()}!"
                    } else {
                        "Order cancelled."
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Unable to cancel order" }
            _isBusy.value = false
        }
    }

    fun requestCancellationRefund(order: Order, refundUpiId: String, note: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitPostCancellationRefundRequest(order, refundUpiId, note)
                .onSuccess {
                    _statusBanner.value = "Refund request submitted! Track status in Payment History or My Orders."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not submit refund request"
                }
            _isBusy.value = false
        }
    }

    fun adminProcessRefund(
        order: Order,
        targetRefundStatus: RefundStatus,
        refundAmountInr: Double,
        refundTxnRef: String,
        refundNote: String,
        alsoRestock: Boolean
    ) {
        if (!isFounderAccount) {
            _statusBanner.value = "Only CEO Tribhuvan Goyal can issue or settle customer refunds."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminProcessOrderRefund(
                order = order,
                targetRefundStatus = targetRefundStatus,
                refundAmountInr = refundAmountInr,
                refundTxnRef = refundTxnRef,
                refundNote = refundNote,
                alsoRestock = alsoRestock
            )
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "ORDER_${targetRefundStatus.name}",
                        targetId = order.id,
                        summary = "${targetRefundStatus.label} ₹${refundAmountInr.toInt()} for #${order.id.takeLast(6).uppercase()}${if (refundTxnRef.isNotBlank()) " (UTR: $refundTxnRef)" else ""}"
                    )
                    _statusBanner.value = when (targetRefundStatus) {
                        RefundStatus.REFUND_COMPLETED -> "₹${refundAmountInr.toInt()} refunded & Customer Payment History updated!"
                        RefundStatus.REFUND_PROCESSING -> "Refund marked Processing for customer."
                        RefundStatus.REFUND_DECLINED -> "Refund request marked Declined."
                        else -> "Refund updated."
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update refund" }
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
            val isNew = product.id.isBlank()
            repository.saveProduct(product)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = if (isNew) "PRODUCT_CREATE" else "PRODUCT_UPDATE",
                        targetId = product.id,
                        summary = "${if (isNew) "Added" else "Updated"} ${product.name} (₹${product.priceInr.toInt()}, Stock: ${product.stockCount})"
                    )
                    _statusBanner.value = if (isNew) {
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
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "PRODUCT_DELETE",
                        targetId = product.id,
                        summary = "Removed ${product.name} from catalog"
                    )
                    _statusBanner.value = "Removed ${product.name} from inventory."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to delete product" }
            _isBusy.value = false
        }
    }

    fun adminSeedStarterCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedStarterCatalog()
                .onSuccess { count ->
                    repository.recordAdminLog(
                        actionType = "CATALOG_SEED",
                        targetId = "products",
                        summary = "Loaded $count starter products across 10 categories"
                    )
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
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "ORDER_STATUS_UPDATE",
                        targetId = order.id,
                        summary = "Order #${order.id.takeLast(6).uppercase()} -> ${newStatus.label}"
                    )
                    _statusBanner.value = "Order updated to ${newStatus.label}"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update order status" }
            _isBusy.value = false
        }
    }

    fun adminDispatchOrder(
        order: Order,
        courierPartner: String,
        awbNumber: String,
        trackingUrl: String,
        estimatedDelivery: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val cleanCourier = courierPartner.trim().ifBlank { "Trivokart Local" }.take(60)
            val cleanAwb = ClokartCourierCatalog.sanitizeAwb(awbNumber)
            val cleanEta = estimatedDelivery.trim().take(80)
            val effectiveUrl = trackingUrl.trim().ifBlank {
                ClokartCourierCatalog.buildDefaultTrackingUrl(cleanCourier, cleanAwb)
            }.take(280)
            val note = buildString {
                append("Shipped via $cleanCourier")
                if (cleanAwb.isNotBlank()) append(" • AWB: $cleanAwb")
                if (cleanEta.isNotBlank()) append(" • ETA: $cleanEta")
            }.take(250)

            repository.dispatchOrderWithCourier(
                orderId = order.id,
                courierPartner = cleanCourier,
                awbNumber = cleanAwb,
                trackingUrl = effectiveUrl,
                estimatedDelivery = cleanEta,
                trackingNote = note,
                targetStatus = OrderStatus.SHIPPED
            )
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "ORDER_DISPATCHED",
                        targetId = order.id,
                        summary = "Dispatched #${order.id.takeLast(6).uppercase()} via $cleanCourier${if (cleanAwb.isNotBlank()) " (AWB: $cleanAwb)" else ""}"
                    )
                    _statusBanner.value = "Order shipped via $cleanCourier!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to dispatch order"
                }
            _isBusy.value = false
        }
    }

    private fun hasFleetPermission(): Boolean =
        isFounderAccount || isAuthorizedEmployee.value

    private fun logIfCeo(actionType: String, targetId: String, summary: String) {
        if (isFounderAccount) {
            viewModelScope.launch {
                repository.recordAdminLog(actionType, targetId, summary)
            }
        }
    }

    fun adminSaveDeliveryPartner(
        name: String,
        email: String,
        phone: String,
        vehicle: String,
        active: Boolean = true,
        codLimitInr: Double = DeliveryPartner.DEFAULT_RIDER_COD_LIMIT_INR
    ) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO Tribhuvan Goyal or Authorized Employees can manage delivery riders."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveDeliveryPartner(
                name = name,
                email = email,
                phone = phone,
                vehicle = vehicle,
                active = active,
                codLimitInr = codLimitInr
            )
                .onSuccess {
                    logIfCeo(
                        actionType = "RIDER_SAVED",
                        targetId = email.trim().lowercase(),
                        summary = "Saved delivery partner ${name.trim()} (${email.trim().lowercase()})"
                    )
                    _statusBanner.value = "${name.trim()} added to Trivokart Delivery fleet!"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save delivery partner" }
            _isBusy.value = false
        }
    }

    fun adminToggleDeliveryPartnerActive(partner: DeliveryPartner) {
        if (!hasFleetPermission()) return
        viewModelScope.launch {
            _isBusy.value = true
            val nextActive = !partner.active
            repository.saveDeliveryPartner(
                name = partner.name,
                email = partner.email,
                phone = partner.phone,
                vehicle = partner.vehicle,
                active = nextActive,
                facePhotoBase64 = partner.facePhotoBase64,
                emergencyPhone = partner.emergencyPhone,
                idProofLast4 = partner.idProofLast4,
                codLimitInr = partner.codLimitInr
            )
                .onSuccess {
                    logIfCeo(
                        actionType = "RIDER_STATUS_TOGGLED",
                        targetId = partner.email,
                        summary = "${partner.name} marked ${if (nextActive) "Active" else "Paused"}"
                    )
                    _statusBanner.value = "${partner.name} is now ${if (nextActive) "Active" else "Paused"}"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update rider status" }
            _isBusy.value = false
        }
    }

    fun staffUpdateRiderCodLimit(partner: DeliveryPartner, newLimitInr: Double) {
        if (!hasFleetPermission()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateRiderCodLimit(partner.email, newLimitInr)
                .onSuccess {
                    logIfCeo(
                        actionType = "RIDER_COD_CAP_UPDATED",
                        targetId = partner.email,
                        summary = "Updated ${partner.name} COD cap to ₹${newLimitInr.toInt()}"
                    )
                    _statusBanner.value = "${partner.name} COD cash limit set to ₹${newLimitInr.toInt()}."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update COD cap" }
            _isBusy.value = false
        }
    }

    fun adminDeleteDeliveryPartner(partner: DeliveryPartner) {
        if (!isFounderAccount) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteDeliveryPartner(partner.email)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "RIDER_REMOVED",
                        targetId = partner.email,
                        summary = "Removed delivery partner ${partner.name} (${partner.email})"
                    )
                    _statusBanner.value = "${partner.name} removed from fleet"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove rider" }
            _isBusy.value = false
        }
    }

    fun adminAssignOwnRider(
        order: Order,
        rider: DeliveryPartner,
        estimatedDelivery: String,
        pickupLocation: String = ""
    ) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO Tribhuvan Goyal or Authorized Employees can assign delivery riders."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val otp = AdminSecurityHelper.generateFourDigitOtp()
            val otpHash = AdminSecurityHelper.hashDeliveryOtp(order.id, otp)
            repository.assignOrderToOwnRider(
                order = order,
                rider = rider,
                estimatedDelivery = estimatedDelivery,
                otp = otp,
                otpHash = otpHash,
                pickupLocation = pickupLocation
            )
                .onSuccess {
                    logIfCeo(
                        actionType = "OWN_RIDER_ASSIGNED",
                        targetId = order.id,
                        summary = "Assigned #${order.id.takeLast(6).uppercase()} to ${rider.name} (${rider.email})"
                    )
                    _statusBanner.value = "Assigned to ${rider.name}! Pickup hub & route details shared in Rider App."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to assign delivery rider" }
            _isBusy.value = false
        }
    }

    fun riderStartDelivery(order: Order) {
        val rider = myRiderProfile.value
        val riderName = rider?.name
            ?.ifBlank { currentUserName }
            ?: currentUserName.ifBlank { "Trivokart Partner" }
        val assignedList = (riderAssignedOrdersState.value as? UiState.Success)?.data.orEmpty()
        val unsettledCodTotal = assignedList
            .filter {
                it.paymentMethod == PaymentMethod.COD.name &&
                    it.status == OrderStatus.DELIVERED.name &&
                    !it.codSettledToCompany
            }
            .sumOf { it.totalInr }
        val codCap = rider?.codLimitInr ?: DeliveryPartner.DEFAULT_RIDER_COD_LIMIT_INR
        if (rider != null &&
            order.paymentMethod == PaymentMethod.COD.name &&
            unsettledCodTotal >= codCap
        ) {
            _statusBanner.value =
                "COD Account Paused! Deposit your collected ₹${unsettledCodTotal.toInt()} cash to Trivokart (limit ₹${codCap.toInt()}) before picking up new COD orders."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.riderMarkOutForDelivery(order, riderName)
                .onSuccess {
                    _statusBanner.value = "Pickup confirmed! Navigate via Google Maps to customer, then tap Generate OTP & Send SMS."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Could not confirm pickup" }
            _isBusy.value = false
        }
    }

    fun riderGenerateAndSendDeliveryOtp(order: Order, onOtpReadyForSms: (String) -> Unit) {
        val riderName = myRiderProfile.value?.name
            ?.ifBlank { currentUserName }
            ?: currentUserName.ifBlank { "Trivokart Partner" }
        viewModelScope.launch {
            _isBusy.value = true
            val otp = AdminSecurityHelper.generateFourDigitOtp()
            val otpHash = AdminSecurityHelper.hashDeliveryOtp(order.id, otp)
            repository.riderGenerateAndSendDeliveryOtp(
                order = order,
                otp = otp,
                otpHash = otpHash,
                riderName = riderName
            )
                .onSuccess {
                    _statusBanner.value = "Doorstep OTP generated! Opening SMS for ${order.customerPhone}."
                    onOtpReadyForSms(otp)
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Could not generate delivery OTP" }
            _isBusy.value = false
        }
    }

    fun riderCompleteDelivery(order: Order, enteredOtp: String) {
        val riderName = myRiderProfile.value?.name
            ?.ifBlank { currentUserName }
            ?: currentUserName.ifBlank { "Trivokart Partner" }
        viewModelScope.launch {
            _isBusy.value = true
            repository.riderCompleteDeliveryWithOtp(order, enteredOtp, riderName)
                .onSuccess {
                    _statusBanner.value = if (order.paymentMethod == PaymentMethod.COD.name) {
                        "Order #${order.id.takeLast(6).uppercase()} delivered! Please deposit ₹${order.totalInr.toInt()} COD cash to Trivokart."
                    } else {
                        "Order #${order.id.takeLast(6).uppercase()} delivered & OTP verified!"
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "OTP verification failed" }
            _isBusy.value = false
        }
    }

    fun submitRiderOnboardingRequest(
        name: String,
        phone: String,
        vehicle: String,
        city: String,
        facePhotoBase64: String,
        emergencyPhone: String,
        idProofLast4: String
    ) {
        if (!isEmailVerified || currentUserEmail.isBlank()) {
            _statusBanner.value = "Please sign in with a verified Google account first."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitDeliveryPartnerRequest(
                name = name,
                email = currentUserEmail,
                phone = phone,
                vehicle = vehicle,
                city = city,
                facePhotoBase64 = facePhotoBase64,
                emergencyPhone = emergencyPhone,
                idProofLast4 = idProofLast4
            )
                .onSuccess {
                    _statusBanner.value = "Application & Face Photo sent! Ask CEO or Authorized Employee for your 6-digit Login OTP."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to submit application" }
            _isBusy.value = false
        }
    }

    fun verifyAndActivateRiderOtp(
        enteredOtp: String,
        capturedFaceBase64: String = "",
        phoneOverride: String = "",
        emergencyPhoneOverride: String = "",
        idLast4Override: String = ""
    ) {
        val request = myDeliveryRequest.value
        if (request == null) {
            _statusBanner.value = "No pending rider application found for $currentUserEmail."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.activateDeliveryPartnerWithOtp(
                request = request,
                enteredOtp = enteredOtp,
                capturedFaceBase64 = capturedFaceBase64,
                phoneOverride = phoneOverride,
                emergencyPhoneOverride = emergencyPhoneOverride,
                idLast4Override = idLast4Override
            )
                .onSuccess {
                    _statusBanner.value = "Welcome to Trivokart Delivery! Your verified rider account is active."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "OTP activation failed" }
            _isBusy.value = false
        }
    }

    fun riderToggleOnlineStatus(online: Boolean) {
        val profile = myRiderProfile.value ?: return
        if (!profile.active) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.toggleRiderOnlineStatus(profile.email, online)
                .onSuccess {
                    _statusBanner.value = if (online) {
                        "You are now ONLINE and ready for deliveries!"
                    } else {
                        "You are now OFFLINE."
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update duty status" }
            _isBusy.value = false
        }
    }

    fun riderSubmitCodSettlement(
        amountInr: Double,
        paymentMode: CodPaymentMode,
        referenceCode: String,
        orderIds: List<String>,
        notes: String
    ) {
        val rider = myRiderProfile.value
        if (rider == null || !rider.active) {
            _statusBanner.value = "Only active riders can submit COD settlements."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitRiderCodSettlement(
                rider = rider,
                amountInr = amountInr,
                paymentMode = paymentMode,
                referenceCode = referenceCode,
                orderIds = orderIds,
                notes = notes
            )
                .onSuccess {
                    _statusBanner.value = "COD deposit proof (₹${amountInr.toInt()}) submitted for Company verification!"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Could not submit COD deposit" }
            _isBusy.value = false
        }
    }

    fun staffVerifyCodSettlement(settlement: CodSettlement, approve: Boolean, notes: String = "") {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO or Authorized Employees can verify COD deposits."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.verifyCodSettlement(settlement, approve, notes)
                .onSuccess {
                    logIfCeo(
                        actionType = if (approve) "COD_SETTLEMENT_VERIFIED" else "COD_SETTLEMENT_REJECTED",
                        targetId = settlement.id,
                        summary = "${if (approve) "Verified" else "Rejected"} ₹${settlement.amountInr.toInt()} COD from ${settlement.riderName} (${settlement.referenceCode})"
                    )
                    _statusBanner.value = if (approve) {
                        "₹${settlement.amountInr.toInt()} COD settlement verified! Rider limit restored."
                    } else {
                        "COD deposit rejected — rider notified to re-verify."
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Could not process COD verification" }
            _isBusy.value = false
        }
    }

    fun adminApproveRiderRequest(request: DeliveryPartnerRequest) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO Tribhuvan Goyal or Authorized Employees can generate rider OTPs."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val otp6 = AdminSecurityHelper.generateSixDigitOtp()
            val otpHash = AdminSecurityHelper.hashOnboardingOtp(request.email, otp6)
            repository.approveDeliveryPartnerRequest(request, otp6, otpHash)
                .onSuccess {
                    logIfCeo(
                        actionType = "RIDER_OTP_APPROVED",
                        targetId = request.email,
                        summary = "Issued 6-digit onboarding OTP for ${request.name} (${request.email})"
                    )
                    _lastGeneratedRiderOtp.value = RiderOtpDispatchInfo(
                        riderName = request.name,
                        riderEmail = request.email,
                        riderPhone = request.phone,
                        otp6 = otp6
                    )
                    _statusBanner.value = "OTP $otp6 generated for ${request.name}! Send SMS to ${request.phone}."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to approve rider request" }
            _isBusy.value = false
        }
    }

    fun adminRejectRiderRequest(request: DeliveryPartnerRequest, reason: String) {
        if (!hasFleetPermission()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.rejectDeliveryPartnerRequest(request.email, reason)
                .onSuccess {
                    logIfCeo(
                        actionType = "RIDER_REQUEST_REJECTED",
                        targetId = request.email,
                        summary = "Declined rider request from ${request.name} (${request.email})"
                    )
                    _statusBanner.value = "Request from ${request.name} declined."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to reject request" }
            _isBusy.value = false
        }
    }

    fun adminIssueDirectRiderInvite(
        name: String,
        email: String,
        phone: String,
        vehicle: String,
        city: String
    ) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO Tribhuvan Goyal or Authorized Employees can issue rider OTP invites."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val otp6 = AdminSecurityHelper.generateSixDigitOtp()
            val otpHash = AdminSecurityHelper.hashOnboardingOtp(email, otp6)
            repository.issueDirectRiderInviteOtp(name, email, phone, vehicle, city, otp6, otpHash)
                .onSuccess {
                    logIfCeo(
                        actionType = "RIDER_OTP_INVITE",
                        targetId = email.trim().lowercase(),
                        summary = "Issued direct 6-digit OTP invite for ${name.trim()} (${email.trim().lowercase()})"
                    )
                    _lastGeneratedRiderOtp.value = RiderOtpDispatchInfo(
                        riderName = name.trim(),
                        riderEmail = email.trim().lowercase(),
                        riderPhone = phone.trim(),
                        otp6 = otp6
                    )
                    _statusBanner.value = "OTP $otp6 created for ${name.trim()}! Send SMS to ${phone.trim()}."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to create rider OTP invite" }
            _isBusy.value = false
        }
    }

    fun adminSaveStaffEmployee(
        name: String,
        email: String,
        phone: String,
        role: StaffRole,
        active: Boolean = true,
        upiId: String = "",
        photoBase64: String = "",
        monthlySalaryInr: Double = 0.0,
        departmentNote: String = ""
    ) {
        if (!isFounderAccount) {
            _statusBanner.value = "Only Founder Tribhuvan Goyal can add or update authorized employees."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveStaffEmployee(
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
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "EMPLOYEE_SAVED",
                        targetId = email.trim().lowercase(),
                        summary = "Authorized employee ${name.trim()} (${email.trim().lowercase()}) as ${role.label}"
                    )
                    _statusBanner.value = "${name.trim()} saved in Office Employee Directory!"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save employee" }
            _isBusy.value = false
        }
    }

    fun adminToggleStaffEmployeeActive(employee: StaffEmployee) {
        if (!isFounderAccount) return
        viewModelScope.launch {
            _isBusy.value = true
            val nextActive = !employee.active
            repository.saveStaffEmployee(
                name = employee.name,
                email = employee.email,
                phone = employee.phone,
                role = StaffRole.fromRaw(employee.role),
                active = nextActive,
                upiId = employee.upiId,
                photoBase64 = employee.photoBase64,
                monthlySalaryInr = employee.monthlySalaryInr,
                departmentNote = employee.departmentNote
            )
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "EMPLOYEE_STATUS_TOGGLED",
                        targetId = employee.email,
                        summary = "Employee ${employee.name} marked ${if (nextActive) "Active" else "Paused"}"
                    )
                    _statusBanner.value = "${employee.name} access ${if (nextActive) "activated" else "paused"}."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update employee status" }
            _isBusy.value = false
        }
    }

    fun adminDeleteStaffEmployee(employee: StaffEmployee) {
        if (!isFounderAccount) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteStaffEmployee(employee.email)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "EMPLOYEE_REMOVED",
                        targetId = employee.email,
                        summary = "Removed employee authorization for ${employee.name} (${employee.email})"
                    )
                    _statusBanner.value = "Removed ${employee.name} from authorized employees."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove employee" }
            _isBusy.value = false
        }
    }

    fun adminPayEmployeeSalary(
        employee: StaffEmployee,
        salaryMonth: String,
        baseSalaryInr: Double,
        bonusInr: Double,
        deductionInr: Double,
        paymentMode: SalaryPaymentMode,
        transactionRef: String,
        employeeUpiId: String,
        notes: String,
        entryType: SalaryEntryType = SalaryEntryType.SALARY,
        onPaid: () -> Unit = {}
    ) {
        if (!isFounderAccount) {
            _statusBanner.value = "Only Founder Tribhuvan Goyal can record employee salary or receipt entries."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val net = baseSalaryInr + bonusInr - deductionInr
            repository.createSalaryPayout(
                employee = employee,
                salaryMonth = salaryMonth,
                baseSalaryInr = baseSalaryInr,
                bonusInr = bonusInr,
                deductionInr = deductionInr,
                paymentMode = paymentMode,
                transactionRef = transactionRef,
                employeeUpiIdOverride = employeeUpiId,
                notes = notes,
                entryType = entryType
            )
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "EMPLOYEE_${entryType.name}",
                        targetId = employee.email,
                        summary = "${entryType.label} ₹${net.toInt()} for ${employee.name} ($salaryMonth • Ref: ${transactionRef.trim()})"
                    )
                    _statusBanner.value = "${entryType.label} (₹${net.toInt()}) recorded for ${employee.name}!"
                    onPaid()
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to record employee ledger entry" }
            _isBusy.value = false
        }
    }

    fun employeeConfirmSalaryReceipt(payout: SalaryPayout) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.confirmSalaryReceipt(payout.id)
                .onSuccess {
                    _statusBanner.value = "Salary of ₹${payout.netPaidInr.toInt()} (${payout.salaryMonth}) marked received!"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Could not confirm salary receipt" }
            _isBusy.value = false
        }
    }

    fun adminConfirmUpiPayment(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.syncOrderPaymentStatusForAdmin(
                order = order,
                newPaymentStatus = "PAID",
                trackingNote = "UPI payment verified by CEO • ${order.trackingNote}".take(250)
            )
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "UPI_PAYMENT_VERIFIED",
                        targetId = order.id,
                        summary = "CEO verified UPI ₹${order.totalInr.toInt()} (Ref: ${order.upiTxnRef})"
                    )
                    _statusBanner.value = "UPI payment confirmed as PAID & synced to Payment History!"
                }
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
                        .onSuccess {
                            repository.recordAdminLog(
                                actionType = "RETURN_APPROVED",
                                targetId = order.id,
                                summary = "Approved ${order.returnType} for #${order.id.takeLast(6).uppercase()}"
                            )
                            _statusBanner.value = "Approved & pickup scheduled"
                        }
                        .onFailure { err -> _statusBanner.value = err.message ?: "Update failed" }
                }
                "COMPLETE_RESTOCK" -> {
                    val note = if (order.returnType == OrderReturnType.REPLACEMENT.name) {
                        "Replacement delivered & original item restocked"
                    } else {
                        "Return picked up, stock restored & refund settled"
                    }
                    repository.completeReturnAndRestock(order, note)
                        .onSuccess {
                            repository.recordAdminLog(
                                actionType = "RETURN_COMPLETED_RESTOCK",
                                targetId = order.id,
                                summary = "Completed ${order.returnType} & restored stock for #${order.id.takeLast(6).uppercase()}"
                            )
                            _statusBanner.value = "Return/Replacement settled & stock restored!"
                        }
                        .onFailure { err -> _statusBanner.value = err.message ?: "Restock failed" }
                }
                "REJECT" -> {
                    repository.updateOrderStatus(
                        orderId = order.id,
                        newStatus = OrderStatus.RETURN_REJECTED,
                        trackingNote = "Return/Replacement request reviewed and declined by Trivokart support."
                    )
                        .onSuccess {
                            repository.recordAdminLog(
                                actionType = "RETURN_DECLINED",
                                targetId = order.id,
                                summary = "Declined ${order.returnType} for #${order.id.takeLast(6).uppercase()}"
                            )
                            _statusBanner.value = "Request marked declined"
                        }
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
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "RESTOCK_CANCELLED",
                        targetId = order.id,
                        summary = "Restocked cancelled order #${order.id.takeLast(6).uppercase()}"
                    )
                    _statusBanner.value = "Cancelled items added back to stock!"
                }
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
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "UPI_MERCHANT_UPDATED",
                        targetId = "upi_merchant",
                        summary = "Updated official Merchant UPI to ${upiId.trim()}"
                    )
                    _statusBanner.value = "Official Trivokart UPI ID saved live!"
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save UPI ID" }
            _isBusy.value = false
        }
    }

    fun adminSaveCategoryPhoto(categoryId: String, imageBase64: String, bannerNote: String = "") {
        if (!isFounderAccount) {
            _statusBanner.value = "Only CEO Tribhuvan Goyal can change category images."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCategorySetting(categoryId, imageBase64, bannerNote)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "CATEGORY_PHOTO_UPDATED",
                        targetId = categoryId,
                        summary = if (imageBase64.isBlank()) "Cleared custom photo for $categoryId" else "Updated custom photo for $categoryId"
                    )
                    _statusBanner.value = if (imageBase64.isBlank()) {
                        "Category image reset to icon."
                    } else {
                        "Category photo updated live for all shoppers!"
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update category photo" }
            _isBusy.value = false
        }
    }

    fun staffSaveWarehouse(warehouse: WarehouseHub, onSaved: () -> Unit = {}) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO or Authorized Employees can manage warehouses."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val isNew = warehouse.id.isBlank()
            repository.saveWarehouse(warehouse)
                .onSuccess {
                    logIfCeo(
                        actionType = if (isNew) "WAREHOUSE_ADDED" else "WAREHOUSE_UPDATED",
                        targetId = warehouse.name.take(60),
                        summary = "${if (isNew) "Added" else "Updated"} warehouse ${warehouse.name} (${warehouse.city})"
                    )
                    _statusBanner.value = "${warehouse.name} warehouse saved! Riders can now navigate here."
                    onSaved()
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save warehouse" }
            _isBusy.value = false
        }
    }

    fun adminDeleteWarehouse(warehouse: WarehouseHub) {
        if (!isFounderAccount) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteWarehouse(warehouse.id)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "WAREHOUSE_DELETED",
                        targetId = warehouse.id,
                        summary = "Removed warehouse ${warehouse.name}"
                    )
                    _statusBanner.value = "Removed ${warehouse.name}."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove warehouse" }
            _isBusy.value = false
        }
    }

    fun staffSaveSupplier(supplier: Supplier, onSaved: () -> Unit = {}) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO or Authorized Employees can manage suppliers."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val isNew = supplier.id.isBlank()
            repository.saveSupplier(supplier)
                .onSuccess {
                    logIfCeo(
                        actionType = if (isNew) "SUPPLIER_ADDED" else "SUPPLIER_UPDATED",
                        targetId = supplier.name.take(60),
                        summary = "${if (isNew) "Added" else "Updated"} supplier ${supplier.name}"
                    )
                    _statusBanner.value = "${supplier.name} saved in Suppliers Directory!"
                    onSaved()
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save supplier" }
            _isBusy.value = false
        }
    }

    fun adminDeleteSupplier(supplier: Supplier) {
        if (!isFounderAccount) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteSupplier(supplier.id)
                .onSuccess {
                    repository.recordAdminLog(
                        actionType = "SUPPLIER_DELETED",
                        targetId = supplier.id,
                        summary = "Removed supplier ${supplier.name}"
                    )
                    _statusBanner.value = "Removed supplier ${supplier.name}."
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove supplier" }
            _isBusy.value = false
        }
    }

    fun staffRecordSupplierTransaction(
        supplier: Supplier,
        txnType: SupplierTransactionType,
        amountInr: Double,
        paymentMode: SupplierPaymentMode,
        referenceNo: String,
        notes: String,
        onSaved: () -> Unit = {}
    ) {
        if (!hasFleetPermission()) {
            _statusBanner.value = "Only CEO or Authorized Employees can record supplier payments/receipts."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createSupplierTransaction(
                supplier = supplier,
                txnType = txnType,
                amountInr = amountInr,
                paymentMode = paymentMode,
                referenceNo = referenceNo,
                notes = notes
            )
                .onSuccess {
                    logIfCeo(
                        actionType = "SUPPLIER_${txnType.name}",
                        targetId = supplier.id,
                        summary = "${txnType.label} ₹${amountInr.toInt()} for ${supplier.name}"
                    )
                    _statusBanner.value = "${txnType.label} (₹${amountInr.toInt()}) recorded!"
                    onSaved()
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save supplier entry" }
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
