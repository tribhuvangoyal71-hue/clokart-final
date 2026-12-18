package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminActivityLog
import com.example.model.AdminSecurityConfig
import com.example.model.CartItem
import com.example.model.CategorySetting
import com.example.model.CeoSecretEntry
import com.example.model.ClokartCatalog
import com.example.model.ClokartCourierCatalog
import com.example.model.ClokartPromotions
import com.example.model.CodPaymentMode
import com.example.model.CodSettlement
import com.example.model.CustomerPaymentRecord
import com.example.model.DeliveryActivationOtp
import com.example.model.DeliveryPartner
import com.example.model.DeliveryPartnerRequest
import com.example.model.FOUNDER_EMAIL
import com.example.model.Order
import com.example.model.OrderDeliveryOtp
import com.example.model.OrderLineItem
import com.example.model.OrderReturnType
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.RefundStatus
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
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ClokartRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeActiveProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllProductsForAdmin(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveProduct(product: Product): Result<Unit> {
        val isCreate = product.id.isBlank()
        val path = if (isCreate) "products" else "products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.name.trim().length in 2..120) { "Product name must be 2–120 characters." }
            require(product.priceInr > 0 && product.priceInr <= 10_000_000.0) { "Price must be greater than ₹0." }
            require(product.stockCount in 0..1_000_000) { "Stock count must be 0 or more." }

            val safeImageBase64 = product.imageBase64.take(240_000)
            val safeGallery = product.galleryImages
                .map { it.trim().take(140_000) }
                .filter { it.isNotBlank() && it != safeImageBase64 }
                .distinct()
                .take(4)

            if (isCreate) {
                val docRef = db.collection("products").document()
                val payload = mutableMapOf<String, Any>(
                    "name" to product.name.trim(),
                    "description" to product.description.trim().take(1000),
                    "categoryId" to product.categoryId,
                    "subCategory" to product.subCategory.ifBlank { "General" },
                    "priceInr" to product.priceInr,
                    "originalPriceInr" to product.originalPriceInr.coerceAtLeast(product.priceInr),
                    "sizes" to product.sizes.take(15),
                    "colors" to product.colors.take(15),
                    "designs" to product.designs.take(15),
                    "stockCount" to product.stockCount,
                    "active" to product.active,
                    "featured" to product.featured,
                    "imageKey" to product.imageKey.ifBlank { product.categoryId },
                    "galleryImages" to safeGallery,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeImageBase64.isNotBlank()) {
                    payload["imageBase64"] = safeImageBase64
                }
                docRef.set(payload).await()
            } else {
                val docRef = db.collection("products").document(product.id)
                val updatePayload = mapOf(
                    "name" to product.name.trim(),
                    "description" to product.description.trim().take(1000),
                    "categoryId" to product.categoryId,
                    "subCategory" to product.subCategory.ifBlank { "General" },
                    "priceInr" to product.priceInr,
                    "originalPriceInr" to product.originalPriceInr.coerceAtLeast(product.priceInr),
                    "sizes" to product.sizes.take(15),
                    "colors" to product.colors.take(15),
                    "designs" to product.designs.take(15),
                    "stockCount" to product.stockCount,
                    "active" to product.active,
                    "featured" to product.featured,
                    "imageKey" to product.imageKey.ifBlank { product.categoryId },
                    "imageBase64" to safeImageBase64,
                    "galleryImages" to safeGallery,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank()) { "Product ID required" }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterCatalog(): Result<Int> {
        return try {
            val uid = requireUserId()
            val starterProducts = ClokartCatalog.defaultStarterProducts(uid)
            val batch = db.batch()
            starterProducts.forEachIndexed { idx, product ->
                val docId = "starter_${product.categoryId}_$idx"
                val docRef = db.collection("products").document(docId)
                val payload = mapOf(
                    "name" to product.name,
                    "description" to product.description,
                    "categoryId" to product.categoryId,
                    "subCategory" to product.subCategory,
                    "priceInr" to product.priceInr,
                    "originalPriceInr" to product.originalPriceInr,
                    "sizes" to product.sizes,
                    "colors" to product.colors,
                    "designs" to product.designs,
                    "stockCount" to product.stockCount,
                    "active" to product.active,
                    "featured" to product.featured,
                    "imageKey" to product.imageKey,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(starterProducts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val signedInUid = requireUserId()
            require(profile.fullName.trim().isNotEmpty()) { "Full name is required." }
            val resolvedEmail = (profile.email.ifBlank { auth.currentUser?.email ?: "" }).trim().take(120)
            require(resolvedEmail.length >= 3) { "Verified email is required." }
            val cleanPhone = profile.phone.trim().take(20)
            require(cleanPhone.count { it.isDigit() } >= 10 && cleanPhone.length >= 8) {
                "Valid 10-digit mobile number is required."
            }
            val docRef = db.collection("users").document(signedInUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to profile.fullName.trim().take(100),
                        "email" to resolvedEmail,
                        "phone" to cleanPhone,
                        "addressLine" to profile.addressLine.trim().take(250),
                        "city" to profile.city.trim().take(80),
                        "state" to profile.state.trim().take(80),
                        "pincode" to profile.pincode.trim().take(12),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to signedInUid,
                        "fullName" to profile.fullName.trim().take(100),
                        "email" to (profile.email.ifBlank { auth.currentUser?.email ?: "" }).trim().take(120),
                        "phone" to profile.phone.trim().take(20),
                        "addressLine" to profile.addressLine.trim().take(250),
                        "city" to profile.city.trim().take(80),
                        "state" to profile.state.trim().take(80),
                        "pincode" to profile.pincode.trim().take(12),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CartItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addToCart(userId: String, item: CartItem): Result<Unit> {
        val path = "users/$userId/cart"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write refused" }
            val variantKey = "${item.productId}_${item.selectedSize}_${item.selectedColor}_${item.selectedDesign}"
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(120)
            val docRef = db.collection("users").document(uid).collection("cart").document(variantKey)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val currentQty = existing.getLong("quantity") ?: 1L
                val newQty = (currentQty + item.quantity).coerceIn(1L, 99L)
                docRef.update(
                    mapOf(
                        "productName" to item.productName.take(120),
                        "priceInr" to item.priceInr,
                        "quantity" to newQty,
                        "selectedSize" to item.selectedSize.take(40),
                        "selectedColor" to item.selectedColor.take(40),
                        "selectedDesign" to item.selectedDesign.take(60),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "productId" to item.productId,
                        "productName" to item.productName.take(120),
                        "categoryId" to item.categoryId.take(60),
                        "priceInr" to item.priceInr,
                        "quantity" to item.quantity.coerceIn(1L, 99L),
                        "selectedSize" to item.selectedSize.take(40),
                        "selectedColor" to item.selectedColor.take(40),
                        "selectedDesign" to item.selectedDesign.take(60),
                        "imageKey" to item.imageKey.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(userId: String, cartItemId: String, quantity: Long): Result<Unit> {
        val path = "users/$userId/cart/$cartItemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write refused" }
            val docRef = db.collection("users").document(uid).collection("cart").document(cartItemId)
            if (quantity <= 0L) {
                docRef.delete().await()
            } else {
                docRef.update(
                    mapOf(
                        "quantity" to quantity.coerceIn(1L, 99L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeCartItem(userId: String, cartItemId: String): Result<Unit> {
        val path = "users/$userId/cart/$cartItemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user delete refused" }
            db.collection("users").document(uid).collection("cart").document(cartItemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeWishlistIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/wishlist"
        emitAll(
            db.collection("users").document(userId).collection("wishlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { it.id }.toSet()
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun toggleWishlist(userId: String, productId: String, currentlySaved: Boolean): Result<Boolean> {
        val path = "users/$userId/wishlist/$productId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user wishlist write refused" }
            val docRef = db.collection("users").document(uid).collection("wishlist").document(productId)
            if (currentlySaved) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(
                    mapOf(
                        "productId" to productId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlySaved) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCustomerOrders(userId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user query refused" }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllOrdersForAdmin(): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun placeOrder(userId: String, order: Order, cartItemIds: List<String>): Result<String> {
        val path = "orders"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user order refused" }
            require(order.items.isNotEmpty() && order.items.size <= 6) {
                "Orders support 1 to 6 distinct item lines per checkout for secure price verification."
            }
            require(order.customerPhone.trim().length in 5..20) { "Valid phone number is required." }
            require(order.shippingAddress.trim().length in 5..400) { "Complete delivery address is required." }

            val orderRef = db.collection("orders").document()
            val qtyByProductId = order.items
                .filter { it.productId.isNotBlank() && it.quantity > 0L }
                .groupBy { it.productId }
                .mapValues { (_, items) -> items.sumOf { it.quantity } }

            db.runTransaction { transaction ->
                // 1. Read every product doc before any writes (Firestore transaction invariant)
                val productSnapshots = qtyByProductId.keys.associateWith { prodId ->
                    val prodRef = db.collection("products").document(prodId)
                    prodRef to transaction.get(prodRef)
                }

                // 2. Validate active status & available stock for each item
                val stockUpdates = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Long>>()
                val authoritativePrices = mutableMapOf<String, Double>()
                val authoritativeNames = mutableMapOf<String, String>()

                qtyByProductId.forEach { (prodId, requestedQty) ->
                    val (prodRef, snap) = productSnapshots.getValue(prodId)
                    if (!snap.exists()) {
                        throw IllegalStateException("A product in your cart is no longer available.")
                    }
                    val isActive = snap.getBoolean("active") ?: false
                    val prodName = snap.getString("name") ?: "Item"
                    if (!isActive) {
                        throw IllegalStateException("$prodName is currently unavailable.")
                    }
                    val livePrice = snap.getDouble("priceInr") ?: 0.0
                    if (livePrice <= 0.0) {
                        throw IllegalStateException("Invalid catalog price for $prodName.")
                    }
                    val currentStock = snap.getLong("stockCount") ?: 0L
                    if (currentStock < requestedQty) {
                        throw IllegalStateException(
                            if (currentStock <= 0L) "$prodName is out of stock!"
                            else "Only $currentStock left for $prodName (you requested $requestedQty)."
                        )
                    }
                    authoritativePrices[prodId] = livePrice
                    authoritativeNames[prodId] = prodName
                    stockUpdates.add(prodRef to (currentStock - requestedQty))
                }

                // 3. Recompute authoritative line items, subtotal, coupon discount, and total from server catalog docs
                val authoritativeItems = order.items.map { item ->
                    val serverPrice = authoritativePrices.getValue(item.productId)
                    val serverName = authoritativeNames[item.productId] ?: item.productName
                    OrderLineItem(
                        productId = item.productId,
                        productName = serverName.take(120),
                        priceInr = serverPrice,
                        quantity = item.quantity.coerceIn(1L, 99L),
                        selectedSize = item.selectedSize,
                        selectedColor = item.selectedColor,
                        selectedDesign = item.selectedDesign
                    )
                }
                val authoritativeSubtotal = authoritativeItems.sumOf { it.priceInr * it.quantity }
                val pricing = ClokartPromotions.calculatePricing(authoritativeSubtotal, order.couponCode)

                // 4. Enforce server-verified payment gate: online UPI starts in UPI_VERIFY_PENDING until CEO confirms
                val isOnline = order.paymentMethod == PaymentMethod.ONLINE.name
                val serverPaymentStatus = if (isOnline) "UPI_VERIFY_PENDING" else "PENDING_COD"
                val sanitizedUtr = order.upiTxnRef.trim()
                    .replace(Regex("[^a-zA-Z0-9\\-_]"), "")
                    .take(80)
                val finalUpiRef = if (isOnline) {
                    if (sanitizedUtr.length >= 6) sanitizedUtr
                    else "TRV${System.currentTimeMillis()}"
                } else {
                    ""
                }
                val finalPaymentRef = if (isOnline) "UTR-${finalUpiRef.take(76)}" else "COD-PAY-ON-DELIVERY"

                // 5. Decrement stock atomically
                stockUpdates.forEach { (prodRef, newStock) ->
                    transaction.update(
                        prodRef,
                        mapOf(
                            "stockCount" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val orderTrackingNote = if (isOnline) {
                    "Order placed! UPI payment reference ($finalUpiRef) queued for verification."
                } else {
                    "Order placed! Waiting for Trivokart warehouse packing."
                }.take(250)
                val cleanMerchantUpi = order.merchantUpiId.trim()
                    .takeIf { StorePaymentSettings.upiIdRegex.matches(it) }
                    .orEmpty()
                val cleanChannel = order.paymentChannel.trim()
                    .ifBlank { if (isOnline) "UPI App" else "Cash on Delivery" }
                    .take(40)

                // 6. Create the order document
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "customerName" to order.customerName.trim().take(100),
                    "customerPhone" to order.customerPhone.trim().take(20),
                    "shippingAddress" to order.shippingAddress.trim().take(400),
                    "paymentMethod" to order.paymentMethod,
                    "paymentStatus" to serverPaymentStatus,
                    "paymentRef" to finalPaymentRef,
                    "paymentChannel" to cleanChannel,
                    "subtotalInr" to pricing.subtotalInr,
                    "deliveryFeeInr" to pricing.deliveryFeeInr,
                    "discountInr" to pricing.discountInr,
                    "couponCode" to pricing.appliedCouponCode,
                    "totalInr" to pricing.totalInr,
                    "status" to OrderStatus.PLACED.name,
                    "trackingNote" to orderTrackingNote,
                    "items" to authoritativeItems.map { it.toMap() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isOnline) {
                    payload["upiTxnRef"] = finalUpiRef
                    if (cleanMerchantUpi.isNotBlank()) {
                        payload["merchantUpiId"] = cleanMerchantUpi
                    }
                }
                transaction.set(orderRef, payload)

                // 7. Create customer payment history ledger doc atomically (strictly customer-scoped)
                val itemSummaryTitle = buildPaymentSummaryTitle(authoritativeItems)
                val paymentDocRef = db.collection("users")
                    .document(uid)
                    .collection("payment_history")
                    .document(orderRef.id)
                val paymentPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "orderId" to orderRef.id,
                    "orderShortId" to orderRef.id.takeLast(6).uppercase(),
                    "title" to itemSummaryTitle,
                    "paymentMethod" to order.paymentMethod,
                    "paymentStatus" to serverPaymentStatus,
                    "paymentChannel" to cleanChannel,
                    "merchantUpiId" to cleanMerchantUpi,
                    "upiTxnRef" to finalUpiRef,
                    "paymentRef" to finalPaymentRef,
                    "amountInr" to pricing.totalInr,
                    "orderStatus" to OrderStatus.PLACED.name,
                    "cancelReason" to "",
                    "refundStatus" to RefundStatus.NONE.name,
                    "refundAmountInr" to 0.0,
                    "refundUpiId" to "",
                    "refundTxnRef" to "",
                    "refundNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                transaction.set(paymentDocRef, paymentPayload)

                // 8. Clear checked-out cart items atomically
                cartItemIds.distinct().forEach { cartId ->
                    val cartDoc = db.collection("users").document(uid).collection("cart").document(cartId)
                    transaction.delete(cartDoc)
                }
            }.await()

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun buildPaymentSummaryTitle(items: List<OrderLineItem>): String {
        val firstName = items.firstOrNull()?.productName?.trim().orEmpty().ifBlank { "Trivokart Order" }
        val extraCount = (items.size - 1).coerceAtLeast(0)
        return if (extraCount > 0) {
            "$firstName + $extraCount more".take(160)
        } else {
            firstName.take(160)
        }
    }

    fun observeCustomerPaymentHistory(userId: String): Flow<List<CustomerPaymentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user payment history read refused" }
        val path = "users/$userId/payment_history"
        emitAll(
            db.collection("users").document(userId).collection("payment_history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomerPaymentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun syncOrderPaymentStatusForAdmin(
        order: Order,
        newPaymentStatus: String,
        trackingNote: String
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val payRef = if (order.userId.isNotBlank()) {
                db.collection("users").document(order.userId).collection("payment_history").document(order.id)
            } else null
            val payExists = payRef?.get()?.await()?.exists() == true
            val batch = db.batch()
            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "paymentStatus" to newPaymentStatus,
                    "trackingNote" to trackingNote.trim().take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (payRef != null) {
                if (payExists) {
                    batch.update(
                        payRef,
                        mapOf(
                            "paymentStatus" to newPaymentStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        payRef,
                        buildPaymentHistoryFallbackPayload(
                            order = order.copy(paymentStatus = newPaymentStatus),
                            refundStatusOverride = order.refundStatus.ifBlank { RefundStatus.NONE.name }
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun buildPaymentHistoryFallbackPayload(
        order: Order,
        refundStatusOverride: String? = null
    ): Map<String, Any> {
        val effectiveRefundStatus = (refundStatusOverride ?: order.refundStatus)
            .ifBlank { RefundStatus.NONE.name }
        return mapOf(
            "userId" to order.userId,
            "orderId" to order.id,
            "orderShortId" to order.id.takeLast(6).uppercase(),
            "title" to buildPaymentSummaryTitle(order.items),
            "paymentMethod" to order.paymentMethod,
            "paymentStatus" to order.paymentStatus,
            "paymentChannel" to order.paymentChannel.ifBlank {
                if (order.paymentMethod == PaymentMethod.ONLINE.name) "UPI App" else "Cash on Delivery"
            }.take(40),
            "merchantUpiId" to order.merchantUpiId.take(100),
            "upiTxnRef" to order.upiTxnRef.take(80),
            "paymentRef" to order.paymentRef.take(80),
            "amountInr" to order.totalInr.coerceAtLeast(1.0),
            "orderStatus" to order.status,
            "cancelReason" to order.cancelReason.take(300),
            "refundStatus" to effectiveRefundStatus,
            "refundAmountInr" to order.refundAmountInr.coerceAtLeast(0.0),
            "refundUpiId" to order.refundUpiId.take(100),
            "refundTxnRef" to order.refundTxnRef.take(80),
            "refundNote" to order.refundNote.take(250),
            "createdAt" to (order.createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun updateOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        trackingNote: String,
        paymentStatus: String? = null
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "trackingNote" to trackingNote.trim().take(250),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (paymentStatus != null) {
                updates["paymentStatus"] = paymentStatus
            }
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dispatchOrderWithCourier(
        orderId: String,
        courierPartner: String,
        awbNumber: String,
        trackingUrl: String,
        estimatedDelivery: String,
        trackingNote: String,
        targetStatus: OrderStatus = OrderStatus.SHIPPED
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val cleanCourier = courierPartner.trim().take(60)
            val cleanAwb = ClokartCourierCatalog.sanitizeAwb(awbNumber)
            require(ClokartCourierCatalog.isValidAwbOrBlank(cleanAwb)) {
                "AWB number must be 3–60 letters/digits (or leave blank for local delivery)."
            }
            val cleanUrl = trackingUrl.trim().take(280)
            require(ClokartCourierCatalog.isValidHttpsUrlOrBlank(cleanUrl)) {
                "Tracking URL must start with https:// (or leave blank)."
            }
            val cleanEta = estimatedDelivery.trim().take(80)
            val updates = mapOf<String, Any>(
                "status" to targetStatus.name,
                "courierPartner" to cleanCourier,
                "awbNumber" to cleanAwb,
                "trackingUrl" to cleanUrl,
                "estimatedDelivery" to cleanEta,
                "trackingNote" to trackingNote.trim().take(250),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllDeliveryPartners(): Flow<List<DeliveryPartner>> = flow {
        val uid = requireUserId()
        val path = "delivery_partners"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeliveryPartner::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<DeliveryPartner> { it.active }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyDeliveryPartnerProfile(email: String): Flow<DeliveryPartner?> = flow {
        val uid = requireUserId()
        val normalized = email.trim().lowercase()
        if (normalized.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "delivery_partners/$normalized"
        emitAll(
            db.collection("delivery_partners").document(normalized)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DeliveryPartner::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    // Non-riders get permission denied when probing delivery_partners/{email}; emit null safely
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(null)
                    } else {
                        logStreamErrorIfAuthenticated(error, OperationType.GET, path, uid)
                        throw error
                    }
                }
        )
    }

    suspend fun saveDeliveryPartner(
        name: String,
        email: String,
        phone: String,
        vehicle: String,
        active: Boolean = true,
        facePhotoBase64: String = "",
        emergencyPhone: String = "",
        idProofLast4: String = "",
        codLimitInr: Double = DeliveryPartner.DEFAULT_RIDER_COD_LIMIT_INR
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val path = "delivery_partners/$cleanEmail"
        return try {
            val uid = requireUserId()
            require(cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Enter a valid rider Gmail address (e.g. raju@gmail.com)."
            }
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Rider name must be at least 2 characters." }
            val cleanPhone = phone.trim().take(20)
            require(cleanPhone.length >= 8 && cleanPhone.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit rider mobile number."
            }
            val cleanVehicle = vehicle.trim().ifBlank { "Bike • Local Hub" }.take(60)
            val safeCap = codLimitInr.coerceIn(500.0, 100_000.0)

            val docRef = db.collection("delivery_partners").document(cleanEmail)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "vehicle" to cleanVehicle,
                    "active" to active,
                    "codLimitInr" to safeCap,
                    "addedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (facePhotoBase64.length >= 50) {
                    updates["facePhotoBase64"] = facePhotoBase64.take(220_000)
                }
                if (emergencyPhone.isNotBlank()) {
                    updates["emergencyPhone"] = emergencyPhone.trim().take(20)
                }
                if (idProofLast4.isNotBlank()) {
                    updates["idProofLast4"] = idProofLast4.trim().take(8)
                }
                docRef.update(updates).await()
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicle" to cleanVehicle,
                        "facePhotoBase64" to facePhotoBase64.take(220_000),
                        "emergencyPhone" to emergencyPhone.trim().take(20),
                        "idProofLast4" to idProofLast4.trim().take(8),
                        "codLimitInr" to safeCap,
                        "active" to active,
                        "online" to true,
                        "addedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRiderCodLimit(riderEmail: String, codLimitInr: Double): Result<Unit> {
        val cleanEmail = riderEmail.trim().lowercase()
        val path = "delivery_partners/$cleanEmail"
        return try {
            requireUserId()
            val safeCap = codLimitInr.coerceIn(500.0, 100_000.0)
            db.collection("delivery_partners").document(cleanEmail).update(
                mapOf(
                    "codLimitInr" to safeCap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDeliveryPartner(riderEmail: String): Result<Unit> {
        val cleanEmail = riderEmail.trim().lowercase()
        val path = "delivery_partners/$cleanEmail"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("delivery_partners").document(cleanEmail))
            batch.delete(db.collection("delivery_requests").document(cleanEmail))
            batch.delete(db.collection("delivery_otp_codes").document(cleanEmail))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMyDeliveryRequest(email: String): Flow<DeliveryPartnerRequest?> = flow {
        val uid = requireUserId()
        val normalized = email.trim().lowercase()
        if (normalized.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "delivery_requests/$normalized"
        emitAll(
            db.collection("delivery_requests").document(normalized)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DeliveryPartnerRequest::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(null)
                    } else {
                        logStreamErrorIfAuthenticated(error, OperationType.GET, path, uid)
                        throw error
                    }
                }
        )
    }

    suspend fun submitDeliveryPartnerRequest(
        name: String,
        email: String,
        phone: String,
        vehicle: String,
        city: String,
        facePhotoBase64: String,
        emergencyPhone: String,
        idProofLast4: String
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val path = "delivery_requests/$cleanEmail"
        return try {
            val uid = requireUserId()
            require(cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Verified Gmail address required to join Trivokart Delivery."
            }
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Enter your full name (at least 2 characters)." }
            val cleanPhone = phone.trim().take(20)
            require(cleanPhone.length >= 8 && cleanPhone.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit mobile number."
            }
            val cleanEmergency = emergencyPhone.trim().take(20)
            require(cleanEmergency.length >= 8 && cleanEmergency.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit emergency family contact number."
            }
            val cleanId4 = idProofLast4.trim().uppercase().take(4)
            require(cleanId4.length == 4) {
                "Enter last 4 digits/letters of Aadhaar or Driving Licence."
            }
            val cleanFace = facePhotoBase64.take(220_000)
            require(cleanFace.length >= 50) {
                "Live rider face photo is mandatory for customer safety."
            }
            val cleanVehicle = vehicle.trim().ifBlank { "Bike" }.take(60)
            require(cleanVehicle.length >= 2) { "Select your delivery vehicle." }
            val cleanCity = city.trim().take(80)
            require(cleanCity.length >= 2) { "Enter your city / delivery area." }

            val docRef = db.collection("delivery_requests").document(cleanEmail)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val existingStatus = existing.getString("status") ?: "PENDING"
                if (existingStatus == "APPROVED_OTP_SENT") {
                    throw IllegalStateException("Already approved! Enter the 6-digit OTP from CEO or Authorized Employee.")
                }
                if (existingStatus == "ACTIVATED") {
                    throw IllegalStateException("Your rider account is already active.")
                }
                docRef.update(
                    mapOf(
                        "uid" to uid,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicle" to cleanVehicle,
                        "city" to cleanCity,
                        "facePhotoBase64" to cleanFace,
                        "emergencyPhone" to cleanEmergency,
                        "idProofLast4" to cleanId4,
                        "status" to "PENDING",
                        "rejectedReason" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicle" to cleanVehicle,
                        "city" to cleanCity,
                        "facePhotoBase64" to cleanFace,
                        "emergencyPhone" to cleanEmergency,
                        "idProofLast4" to cleanId4,
                        "status" to "PENDING",
                        "otpHash" to "",
                        "approvedBy" to "",
                        "rejectedReason" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAllDeliveryRequestsForAdmin(): Flow<List<DeliveryPartnerRequest>> = flow {
        val uid = requireUserId()
        val path = "delivery_requests"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeliveryPartnerRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<DeliveryPartnerRequest> { req ->
                            when (req.status) {
                                "PENDING" -> 0
                                "APPROVED_OTP_SENT" -> 1
                                "REJECTED" -> 2
                                else -> 3
                            }
                        }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllActivationOtpsForAdmin(): Flow<Map<String, String>> = flow {
        val uid = requireUserId()
        val path = "delivery_otp_codes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeliveryActivationOtp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associate { item ->
                        (item.email.ifBlank { item.id }).trim().lowercase() to item.otp
                    }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun approveDeliveryPartnerRequest(
        request: DeliveryPartnerRequest,
        otp6: String,
        otpHash: String
    ): Result<Unit> {
        val cleanEmail = request.email.trim().lowercase()
        val path = "delivery_requests/$cleanEmail"
        return try {
            val uid = requireUserId()
            require(otp6.matches(Regex("^[0-9]{6}$"))) { "OTP must be 6 digits." }
            val batch = db.batch()
            val reqRef = db.collection("delivery_requests").document(cleanEmail)
            batch.update(
                reqRef,
                mapOf(
                    "status" to "APPROVED_OTP_SENT",
                    "otpHash" to otpHash,
                    "approvedBy" to uid,
                    "rejectedReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val otpRef = db.collection("delivery_otp_codes").document(cleanEmail)
            batch.set(
                otpRef,
                mapOf(
                    "email" to cleanEmail,
                    "riderName" to request.name.trim().take(80),
                    "otp" to otp6,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("delivery_partners").document(cleanEmail))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun issueDirectRiderInviteOtp(
        name: String,
        email: String,
        phone: String,
        vehicle: String,
        city: String,
        otp6: String,
        otpHash: String
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val path = "delivery_requests/$cleanEmail"
        return try {
            val uid = requireUserId()
            require(cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Enter a valid rider Gmail address."
            }
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Rider name must be at least 2 characters." }
            val cleanPhone = phone.trim().take(20)
            require(cleanPhone.length >= 8 && cleanPhone.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit rider mobile number."
            }
            val cleanVehicle = vehicle.trim().ifBlank { "Bike" }.take(60)
            val cleanCity = city.trim().ifBlank { "Local Hub" }.take(80)
            require(otp6.matches(Regex("^[0-9]{6}$"))) { "OTP must be 6 digits." }

            val reqRef = db.collection("delivery_requests").document(cleanEmail)
            val existingReq = reqRef.get().await()
            val batch = db.batch()
            if (existingReq.exists()) {
                batch.update(
                    reqRef,
                    mapOf(
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicle" to cleanVehicle,
                        "city" to cleanCity,
                        "status" to "APPROVED_OTP_SENT",
                        "otpHash" to otpHash,
                        "approvedBy" to uid,
                        "rejectedReason" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    reqRef,
                    mapOf(
                        "uid" to "staff_invite",
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicle" to cleanVehicle,
                        "city" to cleanCity,
                        "facePhotoBase64" to "",
                        "emergencyPhone" to "",
                        "idProofLast4" to "",
                        "status" to "APPROVED_OTP_SENT",
                        "otpHash" to otpHash,
                        "approvedBy" to uid,
                        "rejectedReason" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val otpRef = db.collection("delivery_otp_codes").document(cleanEmail)
            batch.set(
                otpRef,
                mapOf(
                    "email" to cleanEmail,
                    "riderName" to cleanName,
                    "otp" to otp6,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("delivery_partners").document(cleanEmail))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectDeliveryPartnerRequest(riderEmail: String, reason: String): Result<Unit> {
        val cleanEmail = riderEmail.trim().lowercase()
        val path = "delivery_requests/$cleanEmail"
        return try {
            requireUserId()
            val cleanReason = reason.trim().ifBlank { "Not approved right now by company team." }.take(200)
            val batch = db.batch()
            batch.update(
                db.collection("delivery_requests").document(cleanEmail),
                mapOf(
                    "status" to "REJECTED",
                    "otpHash" to "",
                    "rejectedReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("delivery_otp_codes").document(cleanEmail))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun activateDeliveryPartnerWithOtp(
        request: DeliveryPartnerRequest,
        enteredOtp: String,
        capturedFaceBase64: String = "",
        phoneOverride: String = "",
        emergencyPhoneOverride: String = "",
        idLast4Override: String = ""
    ): Result<Unit> {
        val cleanEmail = request.email.trim().lowercase()
        val path = "delivery_partners/$cleanEmail"
        return try {
            requireUserId()
            val cleanOtp = enteredOtp.filter { it.isDigit() }
            require(cleanOtp.length == 6) {
                "Enter the 6-digit Activation OTP from CEO or Authorized Employee."
            }
            require(request.status == "APPROVED_OTP_SENT" && request.otpHash.isNotBlank()) {
                "Your request is still waiting for company OTP approval."
            }
            val computedHash = AdminSecurityHelper.hashOnboardingOtp(cleanEmail, cleanOtp)
            require(computedHash.equals(request.otpHash, ignoreCase = true)) {
                "Wrong 6-digit Activation OTP. Please confirm with CEO or authorized employee."
            }
            val effectiveFace = capturedFaceBase64.takeIf { it.length >= 50 }
                ?: request.facePhotoBase64
            require(effectiveFace.length >= 50) {
                "Take or upload your clear Face Photo before activating rider duty."
            }
            val effectivePhone = phoneOverride.trim().ifBlank { request.phone.trim() }.take(20)
            require(effectivePhone.length >= 8 && effectivePhone.count { it.isDigit() } >= 10) {
                "Valid 10-digit mobile number is required."
            }
            val effectiveEmergency = emergencyPhoneOverride.trim()
                .ifBlank { request.emergencyPhone.trim() }
                .take(20)
            val effectiveId4 = idLast4Override.trim()
                .ifBlank { request.idProofLast4.trim() }
                .uppercase()
                .take(8)
            val vehicleSummary = "${request.vehicle.trim()} • ${request.city.trim()}"
                .trim()
                .trim('•', ' ')
                .take(60)
                .ifBlank { "Bike • Own Fleet" }

            val batch = db.batch()
            batch.set(
                db.collection("delivery_partners").document(cleanEmail),
                mapOf(
                    "email" to cleanEmail,
                    "name" to request.name.trim().take(80),
                    "phone" to effectivePhone,
                    "vehicle" to vehicleSummary,
                    "facePhotoBase64" to effectiveFace.take(220_000),
                    "emergencyPhone" to effectiveEmergency,
                    "idProofLast4" to effectiveId4,
                    "codLimitInr" to DeliveryPartner.DEFAULT_RIDER_COD_LIMIT_INR,
                    "active" to true,
                    "online" to true,
                    "activationOtpHash" to computedHash,
                    "addedBy" to request.approvedBy,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("delivery_requests").document(cleanEmail),
                mapOf(
                    "phone" to effectivePhone,
                    "facePhotoBase64" to effectiveFace.take(220_000),
                    "emergencyPhone" to effectiveEmergency,
                    "idProofLast4" to effectiveId4,
                    "status" to "ACTIVATED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRiderOnlineStatus(riderEmail: String, online: Boolean): Result<Unit> {
        val cleanEmail = riderEmail.trim().lowercase()
        val path = "delivery_partners/$cleanEmail"
        return try {
            requireUserId()
            db.collection("delivery_partners").document(cleanEmail).update(
                mapOf(
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignOrderToOwnRider(
        order: Order,
        rider: DeliveryPartner,
        estimatedDelivery: String,
        otp: String,
        otpHash: String,
        pickupLocation: String = ""
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val cleanEmail = rider.email.trim().lowercase()
            require(cleanEmail.isNotBlank() && order.userId.isNotBlank()) {
                "Invalid rider or customer record."
            }
            val cleanEta = estimatedDelivery.trim().ifBlank { "Today / Tomorrow" }.take(80)
            val cleanPickup = pickupLocation.trim()
                .ifBlank { "Trivokart Central Fulfillment Hub" }
                .take(280)
            val nextStatus = if (order.status == OrderStatus.SHIPPED.name) {
                OrderStatus.SHIPPED
            } else {
                OrderStatus.PACKING
            }
            val awbTag = "TRV-${order.id.takeLast(6).uppercase()}"
            val batch = db.batch()
            val orderRef = db.collection("orders").document(order.id)
            batch.update(
                orderRef,
                mapOf(
                    "status" to nextStatus.name,
                    "courierPartner" to "Trivokart Delivery",
                    "awbNumber" to awbTag,
                    "trackingUrl" to "",
                    "estimatedDelivery" to cleanEta,
                    "assignedRiderEmail" to cleanEmail,
                    "assignedRiderName" to rider.name.trim().take(80),
                    "assignedRiderPhone" to rider.phone.trim().take(20),
                    "assignedRiderFaceBase64" to rider.facePhotoBase64.take(220_000),
                    "pickupLocation" to cleanPickup,
                    "otpSentByRider" to false,
                    "deliveryOtpHash" to otpHash,
                    "deliveryOtpEnteredHash" to "",
                    "trackingNote" to "Assigned to Trivokart Partner ${rider.name.trim().take(40)} • ETA: $cleanEta".take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val otpRef = db.collection("users")
                .document(order.userId)
                .collection("delivery_otps")
                .document(order.id)
            batch.set(
                otpRef,
                mapOf(
                    "orderId" to order.id,
                    "otp" to otp,
                    "riderName" to rider.name.trim().take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCustomerDeliveryOtps(userId: String): Flow<Map<String, String>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/delivery_otps"
        emitAll(
            db.collection("users").document(userId).collection("delivery_otps")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderDeliveryOtp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associate { item ->
                        (item.orderId.ifBlank { item.id }) to item.otp
                    }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRiderAssignedOrders(riderEmail: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val normalized = riderEmail.trim().lowercase()
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("assignedRiderEmail", normalized)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun riderMarkOutForDelivery(order: Order, riderName: String): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val cleanRider = riderName.trim().ifBlank { "Trivokart Partner" }.take(40)
            db.collection("orders").document(order.id).update(
                mapOf(
                    "status" to OrderStatus.SHIPPED.name,
                    "trackingNote" to "Out for delivery with Trivokart Partner $cleanRider".take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun riderGenerateAndSendDeliveryOtp(
        order: Order,
        otp: String,
        otpHash: String,
        riderName: String
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            require(order.userId.isNotBlank()) { "Customer ID missing for order OTP." }
            require(otp.matches(Regex("^[0-9]{4}$"))) { "Delivery OTP must be 4 digits." }
            val cleanRider = riderName.trim().ifBlank { "Trivokart Partner" }.take(40)
            val batch = db.batch()
            val orderRef = db.collection("orders").document(order.id)
            batch.update(
                orderRef,
                mapOf(
                    "deliveryOtpHash" to otpHash,
                    "deliveryOtpEnteredHash" to "",
                    "otpSentByRider" to true,
                    "trackingNote" to "Rider $cleanRider reached customer! 4-digit OTP sent to customer mobile.".take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val otpRef = db.collection("users")
                .document(order.userId)
                .collection("delivery_otps")
                .document(order.id)
            batch.set(
                otpRef,
                mapOf(
                    "orderId" to order.id,
                    "otp" to otp,
                    "riderName" to cleanRider,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun riderCompleteDeliveryWithOtp(
        order: Order,
        enteredOtp: String,
        riderName: String
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val cleanOtp = enteredOtp.filter { it.isDigit() }
            require(cleanOtp.length == 4) { "Enter the 4-digit Delivery OTP from customer's app." }
            val enteredHash = AdminSecurityHelper.hashDeliveryOtp(order.id, cleanOtp)
            if (order.deliveryOtpHash.isNotBlank()) {
                require(enteredHash.equals(order.deliveryOtpHash, ignoreCase = true)) {
                    "Wrong Delivery OTP. Ask customer to check Trivokart -> Orders."
                }
            }
            val cleanRider = riderName.trim().ifBlank { "Trivokart Partner" }.take(40)
            val nextPaymentStatus = if (order.paymentMethod == PaymentMethod.COD.name) {
                "PAID"
            } else {
                order.paymentStatus
            }
            val payTag = if (order.paymentMethod == PaymentMethod.COD.name) {
                " & ₹${order.totalInr.toInt()} COD collected"
            } else {
                ""
            }
            db.collection("orders").document(order.id).update(
                mapOf(
                    "status" to OrderStatus.DELIVERED.name,
                    "paymentStatus" to nextPaymentStatus,
                    "deliveryOtpEnteredHash" to enteredHash,
                    "trackingNote" to "Delivered by $cleanRider (OTP verified$payTag)".take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelCustomerOrder(
        order: Order,
        cancelReason: String = "Cancelled by customer",
        refundUpiId: String = ""
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            check(uid == order.userId) { "Cross-user cancellation refused." }
            require(order.status in listOf(OrderStatus.PLACED.name, OrderStatus.PACKING.name)) {
                "Order cannot be cancelled after shipping."
            }
            val cleanReason = cancelReason.trim().ifBlank { "Cancelled by customer" }.take(300)
            val isOnline = order.paymentMethod == PaymentMethod.ONLINE.name
            val cleanRefundUpi = refundUpiId.trim()
            if (isOnline && cleanRefundUpi.isNotEmpty()) {
                require(StorePaymentSettings.upiIdRegex.matches(cleanRefundUpi)) {
                    "Enter a valid Refund UPI ID (e.g. name@okaxis) or leave blank to add later."
                }
            }
            val hasRefundRequest = isOnline && cleanRefundUpi.isNotEmpty()
            val nextRefundStatus = if (hasRefundRequest) {
                RefundStatus.REFUND_REQUESTED.name
            } else {
                RefundStatus.NOT_REQUIRED.name
            }
            val nextRefundAmount = if (hasRefundRequest) order.totalInr else 0.0
            val refundNote = when {
                hasRefundRequest -> "Refund of ₹${order.totalInr.toInt()} requested to $cleanRefundUpi"
                isOnline -> "Cancelled — submit your UPI ID anytime to claim ₹${order.totalInr.toInt()} refund."
                else -> "COD order cancelled — no refund needed."
            }.take(250)
            val trackingNote = when {
                hasRefundRequest -> "Order cancelled ($cleanReason) • Refund requested to $cleanRefundUpi"
                isOnline -> "Order cancelled ($cleanReason) • Tap 'Request Refund' to receive ₹${order.totalInr.toInt()}"
                else -> "Order cancelled by customer ($cleanReason)"
            }.take(250)

            val payRef = db.collection("users").document(uid).collection("payment_history").document(order.id)
            val payExists = payRef.get().await().exists()

            val batch = db.batch()
            val orderUpdates = mutableMapOf<String, Any>(
                "status" to OrderStatus.CANCELLED.name,
                "cancelReason" to cleanReason,
                "refundStatus" to nextRefundStatus,
                "refundAmountInr" to nextRefundAmount,
                "refundUpiId" to if (hasRefundRequest) cleanRefundUpi else "",
                "refundNote" to refundNote,
                "trackingNote" to trackingNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasRefundRequest) {
                orderUpdates["refundRequestedAt"] = FieldValue.serverTimestamp()
            }
            batch.update(db.collection("orders").document(order.id), orderUpdates)

            if (payExists) {
                batch.update(
                    payRef,
                    mapOf(
                        "orderStatus" to OrderStatus.CANCELLED.name,
                        "cancelReason" to cleanReason,
                        "refundStatus" to nextRefundStatus,
                        "refundAmountInr" to nextRefundAmount,
                        "refundUpiId" to if (hasRefundRequest) cleanRefundUpi else "",
                        "refundNote" to refundNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    payRef,
                    buildPaymentHistoryFallbackPayload(
                        order = order.copy(
                            status = OrderStatus.CANCELLED.name,
                            cancelReason = cleanReason,
                            refundStatus = nextRefundStatus,
                            refundAmountInr = nextRefundAmount,
                            refundUpiId = if (hasRefundRequest) cleanRefundUpi else "",
                            refundNote = refundNote
                        ),
                        refundStatusOverride = nextRefundStatus
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitPostCancellationRefundRequest(
        order: Order,
        refundUpiId: String,
        note: String = ""
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            check(uid == order.userId) { "Cross-user refund claim refused." }
            require(order.status == OrderStatus.CANCELLED.name) {
                "Refund requests after cancellation apply only to cancelled orders."
            }
            require(order.paymentMethod == PaymentMethod.ONLINE.name) {
                "Only online UPI orders are eligible for UPI refunds."
            }
            val cleanUpi = refundUpiId.trim()
            require(StorePaymentSettings.upiIdRegex.matches(cleanUpi)) {
                "Enter a valid UPI ID (e.g. yourname@okicici or mobile@ybl)."
            }
            val refundNote = note.trim().ifBlank {
                "Refund of ₹${order.totalInr.toInt()} requested to $cleanUpi"
            }.take(250)
            val trackingNote = "Refund requested (₹${order.totalInr.toInt()}) to $cleanUpi • Pending CEO payout".take(250)

            val payRef = db.collection("users").document(uid).collection("payment_history").document(order.id)
            val payExists = payRef.get().await().exists()

            val batch = db.batch()
            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "refundStatus" to RefundStatus.REFUND_REQUESTED.name,
                    "refundAmountInr" to order.totalInr,
                    "refundUpiId" to cleanUpi,
                    "refundNote" to refundNote,
                    "refundRequestedAt" to FieldValue.serverTimestamp(),
                    "trackingNote" to trackingNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (payExists) {
                batch.update(
                    payRef,
                    mapOf(
                        "orderStatus" to OrderStatus.CANCELLED.name,
                        "refundStatus" to RefundStatus.REFUND_REQUESTED.name,
                        "refundAmountInr" to order.totalInr,
                        "refundUpiId" to cleanUpi,
                        "refundNote" to refundNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    payRef,
                    buildPaymentHistoryFallbackPayload(
                        order = order.copy(
                            refundStatus = RefundStatus.REFUND_REQUESTED.name,
                            refundAmountInr = order.totalInr,
                            refundUpiId = cleanUpi,
                            refundNote = refundNote
                        ),
                        refundStatusOverride = RefundStatus.REFUND_REQUESTED.name
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminProcessOrderRefund(
        order: Order,
        targetRefundStatus: RefundStatus,
        refundAmountInr: Double,
        refundTxnRef: String,
        refundNote: String,
        alsoRestock: Boolean
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            require(order.status == OrderStatus.CANCELLED.name || order.status.startsWith("RETURN_")) {
                "Order must be cancelled or returned before issuing refund."
            }
            val safeAmount = refundAmountInr.coerceIn(0.0, order.totalInr.coerceAtLeast(1.0))
            val cleanRef = refundTxnRef.trim().take(80)
            if (targetRefundStatus == RefundStatus.REFUND_COMPLETED) {
                require(cleanRef.length >= 4) {
                    "Enter the refund UPI UTR / Bank reference (min 4 characters)."
                }
                require(safeAmount > 0.0) { "Refund amount must be greater than ₹0." }
            }
            val cleanNote = refundNote.trim().ifBlank {
                when (targetRefundStatus) {
                    RefundStatus.REFUND_PROCESSING -> "CEO verified claim • Sending ₹${safeAmount.toInt()} to ${order.refundUpiId.ifBlank { "customer UPI" }}"
                    RefundStatus.REFUND_COMPLETED -> "₹${safeAmount.toInt()} refunded via UTR $cleanRef"
                    RefundStatus.REFUND_DECLINED -> "Refund declined — UPI payment could not be verified or COD order"
                    else -> "Refund updated"
                }
            }.take(250)
            val trackingNote = when (targetRefundStatus) {
                RefundStatus.REFUND_PROCESSING -> "Refund of ₹${safeAmount.toInt()} in progress${if (alsoRestock) " & stock restored" else ""}"
                RefundStatus.REFUND_COMPLETED -> "Cancelled & ₹${safeAmount.toInt()} refunded (UTR: $cleanRef)"
                RefundStatus.REFUND_DECLINED -> "Refund declined • $cleanNote"
                else -> order.trackingNote
            }.take(250)

            val payRef = if (order.userId.isNotBlank()) {
                db.collection("users").document(order.userId).collection("payment_history").document(order.id)
            } else null
            val payExists = payRef?.get()?.await()?.exists() == true

            val qtyByProductId = if (alsoRestock) {
                order.items.filter { it.productId.isNotBlank() && it.quantity > 0L }
                    .groupBy { it.productId }
                    .mapValues { (_, items) -> items.sumOf { it.quantity } }
            } else emptyMap()

            db.runTransaction { transaction ->
                val productSnaps = qtyByProductId.keys.map { prodId ->
                    val ref = db.collection("products").document(prodId)
                    Triple(prodId, ref, transaction.get(ref))
                }
                productSnaps.forEach { (prodId, ref, snap) ->
                    if (snap.exists()) {
                        val current = snap.getLong("stockCount") ?: 0L
                        val addQty = qtyByProductId[prodId] ?: 0L
                        transaction.update(
                            ref,
                            mapOf(
                                "stockCount" to (current + addQty).coerceAtMost(1_000_000L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val orderUpdates = mutableMapOf<String, Any>(
                    "refundStatus" to targetRefundStatus.name,
                    "refundAmountInr" to safeAmount,
                    "refundTxnRef" to cleanRef,
                    "refundNote" to cleanNote,
                    "trackingNote" to trackingNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val nextPayStatus = if (targetRefundStatus == RefundStatus.REFUND_COMPLETED) {
                    orderUpdates["paymentStatus"] = "REFUNDED"
                    orderUpdates["refundCompletedAt"] = FieldValue.serverTimestamp()
                    "REFUNDED"
                } else {
                    order.paymentStatus
                }
                transaction.update(db.collection("orders").document(order.id), orderUpdates)

                if (payRef != null) {
                    if (payExists) {
                        transaction.update(
                            payRef,
                            mapOf(
                                "paymentStatus" to nextPayStatus,
                                "orderStatus" to order.status,
                                "refundStatus" to targetRefundStatus.name,
                                "refundAmountInr" to safeAmount,
                                "refundTxnRef" to cleanRef,
                                "refundNote" to cleanNote,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        transaction.set(
                            payRef,
                            buildPaymentHistoryFallbackPayload(
                                order = order.copy(
                                    paymentStatus = nextPayStatus,
                                    refundStatus = targetRefundStatus.name,
                                    refundAmountInr = safeAmount,
                                    refundTxnRef = cleanRef,
                                    refundNote = cleanNote
                                ),
                                refundStatusOverride = targetRefundStatus.name
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestOrderReturnOrReplacement(
        orderId: String,
        returnType: OrderReturnType,
        reason: String
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val cleanReason = reason.trim()
            require(cleanReason.length in 3..300) {
                "Please enter a clear reason (at least 3 characters)."
            }
            val targetStatus = if (returnType == OrderReturnType.REPLACEMENT) {
                OrderStatus.REPLACEMENT_REQUESTED
            } else {
                OrderStatus.RETURN_REQUESTED
            }
            val note = "${returnType.label} requested: ${cleanReason.take(180)}"
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to targetStatus.name,
                    "returnType" to returnType.name,
                    "returnReason" to cleanReason.take(300),
                    "trackingNote" to note.take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeReturnAndRestock(order: Order, trackingNote: String): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val qtyByProductId = order.items
                .filter { it.productId.isNotBlank() && it.quantity > 0L }
                .groupBy { it.productId }
                .mapValues { (_, items) -> items.sumOf { it.quantity } }

            db.runTransaction { transaction ->
                val productSnaps = qtyByProductId.keys.map { prodId ->
                    val ref = db.collection("products").document(prodId)
                    Triple(prodId, ref, transaction.get(ref))
                }

                productSnaps.forEach { (prodId, ref, snap) ->
                    if (snap.exists()) {
                        val current = snap.getLong("stockCount") ?: 0L
                        val addQty = qtyByProductId[prodId] ?: 0L
                        transaction.update(
                            ref,
                            mapOf(
                                "stockCount" to (current + addQty).coerceAtMost(1_000_000L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val updates = mutableMapOf<String, Any>(
                    "status" to OrderStatus.RETURN_COMPLETED.name,
                    "trackingNote" to trackingNote.trim().take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (order.returnType == OrderReturnType.RETURN.name && order.paymentStatus == "PAID") {
                    updates["paymentStatus"] = "REFUNDED"
                }
                transaction.update(db.collection("orders").document(order.id), updates)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminCancelAndRestockOrder(order: Order): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val qtyByProductId = order.items
                .filter { it.productId.isNotBlank() && it.quantity > 0L }
                .groupBy { it.productId }
                .mapValues { (_, items) -> items.sumOf { it.quantity } }

            db.runTransaction { transaction ->
                val productSnaps = qtyByProductId.keys.map { prodId ->
                    val ref = db.collection("products").document(prodId)
                    Triple(prodId, ref, transaction.get(ref))
                }
                productSnaps.forEach { (prodId, ref, snap) ->
                    if (snap.exists()) {
                        val current = snap.getLong("stockCount") ?: 0L
                        val addQty = qtyByProductId[prodId] ?: 0L
                        transaction.update(
                            ref,
                            mapOf(
                                "stockCount" to (current + addQty).coerceAtMost(1_000_000L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                transaction.update(
                    db.collection("orders").document(order.id),
                    mapOf(
                        "trackingNote" to "Cancelled • Stock restored to Trivokart inventory",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMerchantUpiSettings(): Flow<StorePaymentSettings?> = flow {
        val uid = requireUserId()
        val path = "store_settings/upi_merchant"
        emitAll(
            db.collection("store_settings").document("upi_merchant")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StorePaymentSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveMerchantUpiSettings(
        upiId: String,
        payeeName: String,
        merchantNote: String
    ): Result<Unit> {
        val path = "store_settings/upi_merchant"
        return try {
            val uid = requireUserId()
            val cleanUpi = upiId.trim()
            require(StorePaymentSettings.upiIdRegex.matches(cleanUpi)) {
                "Enter a valid UPI ID (e.g. name@okicici or mobile@ybl)."
            }
            val cleanPayee = payeeName.trim().ifBlank { "Tribhuvan Goyal - Trivokart" }.take(80)
            require(cleanPayee.length >= 2) { "Payee name must be at least 2 characters." }
            val cleanNote = merchantNote.trim().take(120)

            val docRef = db.collection("store_settings").document("upi_merchant")
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "upiId" to cleanUpi,
                        "payeeName" to cleanPayee,
                        "merchantNote" to cleanNote,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "upiId" to cleanUpi,
                        "payeeName" to cleanPayee,
                        "merchantNote" to cleanNote,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getAdminSecurityConfig(): Result<AdminSecurityConfig?> {
        val path = "admin_config/security"
        return try {
            requireUserId()
            val snap = db.collection("admin_config").document("security").get().await()
            val cfg = if (snap.exists()) {
                snap.toObject(
                    AdminSecurityConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
            Result.success(cfg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveAdminSecurityConfig(ceoEmail: String, rawPassword: String): Result<AdminSecurityConfig> {
        val path = "admin_config/security"
        return try {
            val uid = requireUserId()
            val cleanEmail = ceoEmail.trim().lowercase().ifBlank { FOUNDER_EMAIL }
            val validationError = AdminSecurityHelper.validateStrongPassword(rawPassword)
            require(validationError == null) { validationError ?: "Invalid password" }

            val saltHex = AdminSecurityHelper.generateSaltHex()
            val hashHex = AdminSecurityHelper.hashPasswordPbkdf2(saltHex, cleanEmail, rawPassword)

            val docRef = db.collection("admin_config").document("security")
            val existing = docRef.get().await()
            val existingTwoFactor = existing.getBoolean("twoFactorEnabled") ?: false
            val existingTotpSecret = existing.getString("totpSecretBase32") ?: ""
            val existingBiometric = existing.getBoolean("biometricQuickEnabled") ?: true
            val existingLockerKey = existing.getString("lockerKeyHex") ?: ""
            val lockerKeyHex = if (existingLockerKey.length == 64) {
                existingLockerKey
            } else {
                AdminSecurityHelper.generateAesKeyHex()
            }

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "ceoEmail" to cleanEmail,
                        "saltHex" to saltHex,
                        "passwordHashHex" to hashHex,
                        "hashAlgorithm" to AdminSecurityHelper.HASH_ALG_PBKDF2,
                        "lockerKeyHex" to lockerKeyHex,
                        "failedAttempts" to 0L,
                        "lockedUntilEpochMs" to 0L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ceoEmail" to cleanEmail,
                        "saltHex" to saltHex,
                        "passwordHashHex" to hashHex,
                        "hashAlgorithm" to AdminSecurityHelper.HASH_ALG_PBKDF2,
                        "twoFactorEnabled" to false,
                        "totpSecretBase32" to "",
                        "biometricQuickEnabled" to true,
                        "lockerKeyHex" to lockerKeyHex,
                        "failedAttempts" to 0L,
                        "lockedUntilEpochMs" to 0L,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Auto-backup Master Password (AES-256-GCM encrypted) into CEO-only vault for recovery
            runCatching {
                saveCeoSecretEntry(
                    existingId = CeoSecretEntry.DOC_CEO_MASTER_PASSWORD,
                    lockerKeyHex = lockerKeyHex,
                    title = "CEO Vault Master Password",
                    category = VaultEntryCategory.COMPANY_SYSTEM,
                    usernameOrId = cleanEmail,
                    plainSecret = rawPassword,
                    portalUrl = "Trivokart CEO Console & Vault",
                    notes = "Auto-synced Master Security Password (PBKDF2 protected)",
                    systemKey = CeoSecretEntry.SYSTEM_KEY_MASTER_PASSWORD
                )
            }

            Result.success(
                AdminSecurityConfig(
                    id = "security",
                    ceoEmail = cleanEmail,
                    saltHex = saltHex,
                    passwordHashHex = hashHex,
                    hashAlgorithm = AdminSecurityHelper.HASH_ALG_PBKDF2,
                    twoFactorEnabled = existingTwoFactor,
                    totpSecretBase32 = existingTotpSecret,
                    biometricQuickEnabled = existingBiometric,
                    lockerKeyHex = lockerKeyHex,
                    failedAttempts = 0L,
                    lockedUntilEpochMs = 0L,
                    updatedBy = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureVaultLockerKey(currentConfig: AdminSecurityConfig?): Result<String> {
        val path = "admin_config/security"
        if (currentConfig != null && currentConfig.lockerKeyHex.length == 64) {
            return Result.success(currentConfig.lockerKeyHex)
        }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("admin_config").document("security")
            val snap = docRef.get().await()
            require(snap.exists()) { "Create CEO Vault Master Password first." }
            val existingKey = snap.getString("lockerKeyHex") ?: ""
            if (existingKey.length == 64) {
                return Result.success(existingKey)
            }
            val newKey = AdminSecurityHelper.generateAesKeyHex()
            docRef.update(
                mapOf(
                    "lockerKeyHex" to newKey,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(newKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCeoSecretEntries(): Flow<List<CeoSecretEntry>> = flow {
        val uid = requireUserId()
        val path = "ceo_secret_vault"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CeoSecretEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<CeoSecretEntry> {
                            it.systemKey == CeoSecretEntry.SYSTEM_KEY_MASTER_PASSWORD
                        }.thenByDescending { it.updatedAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveCeoSecretEntry(
        existingId: String = "",
        lockerKeyHex: String,
        title: String,
        category: VaultEntryCategory,
        usernameOrId: String,
        plainSecret: String,
        portalUrl: String,
        notes: String,
        systemKey: String = ""
    ): Result<String> {
        val cleanId = existingId.trim().ifBlank { db.collection("ceo_secret_vault").document().id }
        val path = "ceo_secret_vault/$cleanId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.length >= 2) { "Title must be at least 2 characters." }
            val trimmedSecret = plainSecret.trim()
            require(trimmedSecret.isNotEmpty() && trimmedSecret.length <= 2000) {
                "Password / Access Secret cannot be empty."
            }
            require(lockerKeyHex.length == 64) { "Vault encryption key not ready." }

            val (cipherSecret, ivHex) = AdminSecurityHelper.encryptVaultSecret(lockerKeyHex, trimmedSecret)
            val docRef = db.collection("ceo_secret_vault").document(cleanId)
            val existingSnap = docRef.get().await()

            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category.name,
                "usernameOrId" to usernameOrId.trim().take(160),
                "cipherSecret" to cipherSecret,
                "ivHex" to ivHex,
                "portalUrl" to portalUrl.trim().take(240),
                "notes" to notes.trim().take(300),
                "systemKey" to systemKey.trim().take(40),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCeoSecretEntry(entryId: String): Result<Unit> {
        val cleanId = entryId.trim()
        val path = "ceo_secret_vault/$cleanId"
        return try {
            requireUserId()
            require(cleanId.isNotBlank()) { "Invalid vault item ID." }
            db.collection("ceo_secret_vault").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun verifyAdminPasscode(
        enteredEmail: String,
        enteredPassword: String,
        config: AdminSecurityConfig
    ): Boolean = AdminSecurityHelper.verifyPassword(enteredEmail, enteredPassword, config)

    suspend fun recordVaultFailedAttempt(config: AdminSecurityConfig): AdminSecurityConfig {
        val nextFailures = config.failedAttempts + 1L
        val lockUntil = if (nextFailures >= AdminSecurityHelper.MAX_FAILED_ATTEMPTS) {
            System.currentTimeMillis() + AdminSecurityHelper.LOCKOUT_DURATION_MS
        } else {
            config.lockedUntilEpochMs
        }
        return try {
            val uid = requireUserId()
            db.collection("admin_config").document("security").update(
                mapOf(
                    "failedAttempts" to nextFailures,
                    "lockedUntilEpochMs" to lockUntil,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            config.copy(failedAttempts = nextFailures, lockedUntilEpochMs = lockUntil, updatedBy = uid)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            config.copy(failedAttempts = nextFailures, lockedUntilEpochMs = lockUntil)
        }
    }

    suspend fun resetVaultLockoutAndUpgradeIfNeeded(
        config: AdminSecurityConfig,
        rawPasswordIfVerified: String? = null
    ): AdminSecurityConfig {
        val needsUpgrade = rawPasswordIfVerified != null &&
            config.hashAlgorithm != AdminSecurityHelper.HASH_ALG_PBKDF2
        val needsReset = config.failedAttempts > 0L || config.lockedUntilEpochMs > 0L
        if (!needsUpgrade && !needsReset) return config

        return try {
            val uid = requireUserId()
            val updates = mutableMapOf<String, Any>(
                "failedAttempts" to 0L,
                "lockedUntilEpochMs" to 0L,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            var updatedCfg = config.copy(failedAttempts = 0L, lockedUntilEpochMs = 0L, updatedBy = uid)
            if (needsUpgrade && rawPasswordIfVerified != null) {
                val newSalt = AdminSecurityHelper.generateSaltHex()
                val newHash = AdminSecurityHelper.hashPasswordPbkdf2(
                    newSalt,
                    config.ceoEmail.trim().lowercase(),
                    rawPasswordIfVerified
                )
                updates["saltHex"] = newSalt
                updates["passwordHashHex"] = newHash
                updates["hashAlgorithm"] = AdminSecurityHelper.HASH_ALG_PBKDF2
                updatedCfg = updatedCfg.copy(
                    saltHex = newSalt,
                    passwordHashHex = newHash,
                    hashAlgorithm = AdminSecurityHelper.HASH_ALG_PBKDF2
                )
            }
            db.collection("admin_config").document("security").update(updates).await()
            updatedCfg
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            config
        }
    }

    suspend fun updateTwoFactorSettings(
        enabled: Boolean,
        totpSecretBase32: String
    ): Result<Unit> {
        val path = "admin_config/security"
        return try {
            val uid = requireUserId()
            db.collection("admin_config").document("security").update(
                mapOf(
                    "twoFactorEnabled" to enabled,
                    "totpSecretBase32" to if (enabled) totpSecretBase32.trim().uppercase().take(128) else "",
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBiometricQuickEnabled(enabled: Boolean): Result<Unit> {
        val path = "admin_config/security"
        return try {
            val uid = requireUserId()
            db.collection("admin_config").document("security").update(
                mapOf(
                    "biometricQuickEnabled" to enabled,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAdminLogs(): Flow<List<AdminActivityLog>> = flow {
        val uid = requireUserId()
        val path = "admin_logs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(50)
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun recordAdminLog(
        actionType: String,
        targetId: String = "",
        summary: String
    ) {
        try {
            val user = auth.currentUser ?: return
            val payload = mutableMapOf<String, Any>(
                "actorUid" to user.uid,
                "actorEmail" to (user.email ?: FOUNDER_EMAIL).take(120),
                "actionType" to actionType.trim().take(60).ifBlank { "ADMIN_EVENT" },
                "summary" to summary.trim().take(250).ifBlank { "Admin operation" },
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (targetId.isNotBlank()) {
                payload["targetId"] = targetId.trim().take(128)
            }
            db.collection("admin_logs").document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Audit log write should never crash primary UX
        }
    }

    fun observeMyStaffEmployeeProfile(email: String): Flow<StaffEmployee?> = flow {
        val uid = requireUserId()
        val normalized = email.trim().lowercase()
        if (normalized.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "staff_employees/$normalized"
        emitAll(
            db.collection("staff_employees").document(normalized)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StaffEmployee::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(null)
                    } else {
                        logStreamErrorIfAuthenticated(error, OperationType.GET, path, uid)
                        throw error
                    }
                }
        )
    }

    fun observeAllStaffEmployees(): Flow<List<StaffEmployee>> = flow {
        val uid = requireUserId()
        val path = "staff_employees"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffEmployee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<StaffEmployee> { it.active }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveStaffEmployee(
        name: String,
        email: String,
        phone: String,
        role: StaffRole,
        active: Boolean = true,
        upiId: String = "",
        photoBase64: String = "",
        monthlySalaryInr: Double = 0.0,
        departmentNote: String = ""
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val path = "staff_employees/$cleanEmail"
        return try {
            val uid = requireUserId()
            require(cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Enter a valid employee Gmail address."
            }
            require(cleanEmail != FOUNDER_EMAIL) {
                "Founder already holds full CEO access."
            }
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Employee name must be at least 2 characters." }
            val cleanPhone = phone.trim().take(20)
            require(cleanPhone.length >= 8 && cleanPhone.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit employee mobile number."
            }
            val cleanUpi = upiId.trim()
            if (cleanUpi.isNotEmpty()) {
                require(StorePaymentSettings.upiIdRegex.matches(cleanUpi)) {
                    "Enter a valid employee UPI ID (e.g. name@ybl) or leave blank."
                }
            }
            val safePhoto = photoBase64.trim().take(180_000)
            val safeMonthlySalary = monthlySalaryInr.coerceIn(0.0, 10_000_000.0)
            val safeDeptNote = departmentNote.trim().take(160)

            val docRef = db.collection("staff_employees").document(cleanEmail)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "upiId" to cleanUpi,
                    "monthlySalaryInr" to safeMonthlySalary,
                    "departmentNote" to safeDeptNote,
                    "role" to role.name,
                    "active" to active,
                    "addedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto.isNotBlank()) {
                    updates["photoBase64"] = safePhoto
                }
                docRef.update(updates).await()
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "upiId" to cleanUpi,
                        "photoBase64" to safePhoto,
                        "monthlySalaryInr" to safeMonthlySalary,
                        "departmentNote" to safeDeptNote,
                        "role" to role.name,
                        "active" to active,
                        "addedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStaffEmployee(empEmail: String): Result<Unit> {
        val cleanEmail = empEmail.trim().lowercase()
        val path = "staff_employees/$cleanEmail"
        return try {
            requireUserId()
            db.collection("staff_employees").document(cleanEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAllSalaryPayouts(): Flow<List<SalaryPayout>> = flow {
        val uid = requireUserId()
        val path = "salary_payouts"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SalaryPayout::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMySalaryPayouts(employeeEmail: String): Flow<List<SalaryPayout>> = flow {
        val uid = requireUserId()
        val normalized = employeeEmail.trim().lowercase()
        if (normalized.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "salary_payouts"
        emitAll(
            db.collection(path)
                .whereEqualTo("employeeEmail", normalized)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SalaryPayout::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(emptyList())
                    } else {
                        logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                        throw error
                    }
                }
        )
    }

    suspend fun createSalaryPayout(
        employee: StaffEmployee,
        salaryMonth: String,
        baseSalaryInr: Double,
        bonusInr: Double,
        deductionInr: Double,
        paymentMode: SalaryPaymentMode,
        transactionRef: String,
        employeeUpiIdOverride: String = "",
        notes: String = "",
        entryType: SalaryEntryType = SalaryEntryType.SALARY
    ): Result<Unit> {
        val path = "salary_payouts"
        return try {
            val uid = requireUserId()
            val cleanEmail = employee.email.trim().lowercase()
            require(cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Invalid employee email."
            }
            val cleanMonth = salaryMonth.trim().take(40)
            require(cleanMonth.length >= 3) { "Enter period / date label (e.g. December 2026)." }
            require(baseSalaryInr >= 0.0 && baseSalaryInr <= 10_000_000.0) {
                "Base amount cannot be negative."
            }
            require(bonusInr >= 0.0 && bonusInr <= 5_000_000.0) { "Bonus / Receipt amount cannot be negative." }
            require(deductionInr >= 0.0 && deductionInr <= 5_000_000.0) { "Deduction cannot be negative." }
            require((baseSalaryInr + bonusInr + deductionInr) > 0.0) {
                "Enter an amount greater than ₹0."
            }
            val netPaid = baseSalaryInr + bonusInr - deductionInr
            require(netPaid >= -10_000_000.0 && netPaid <= 15_000_000.0) {
                "Net ledger amount out of bounds."
            }
            val cleanRef = transactionRef.trim().take(80)
            require(cleanRef.length >= 3) {
                "Enter UPI UTR, Bank Transfer ref, or Receipt # (min 3 characters)."
            }
            val cleanUpi = employeeUpiIdOverride.trim().ifBlank { employee.upiId.trim() }
            if (cleanUpi.isNotEmpty()) {
                require(StorePaymentSettings.upiIdRegex.matches(cleanUpi)) {
                    "Enter a valid employee UPI ID (e.g. staff@okicici) or leave blank."
                }
            }
            val docRef = db.collection("salary_payouts").document()
            docRef.set(
                mapOf(
                    "employeeEmail" to cleanEmail,
                    "employeeName" to employee.name.trim().take(80),
                    "employeeRole" to employee.role,
                    "employeeUpiId" to cleanUpi,
                    "entryType" to entryType.name,
                    "salaryMonth" to cleanMonth,
                    "baseSalaryInr" to baseSalaryInr,
                    "bonusInr" to bonusInr,
                    "deductionInr" to deductionInr,
                    "netPaidInr" to netPaid,
                    "paymentMode" to paymentMode.name,
                    "transactionRef" to cleanRef,
                    "status" to "PAID",
                    "notes" to notes.trim().take(250),
                    "paidByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmSalaryReceipt(payoutId: String): Result<Unit> {
        val path = "salary_payouts/$payoutId"
        return try {
            requireUserId()
            require(payoutId.isNotBlank()) { "Salary record ID missing." }
            db.collection("salary_payouts").document(payoutId).update(
                mapOf(
                    "status" to "CONFIRMED_BY_EMPLOYEE",
                    "employeeConfirmedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllCodSettlements(): Flow<List<CodSettlement>> = flow {
        val uid = requireUserId()
        val path = "cod_settlements"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CodSettlement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<CodSettlement> { item ->
                            when (item.status) {
                                "PENDING_VERIFY" -> 0
                                "REJECTED" -> 1
                                else -> 2
                            }
                        }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRiderCodSettlements(riderEmail: String): Flow<List<CodSettlement>> = flow {
        val uid = requireUserId()
        val normalized = riderEmail.trim().lowercase()
        if (normalized.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "cod_settlements"
        emitAll(
            db.collection(path)
                .whereEqualTo("riderEmail", normalized)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CodSettlement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(emptyList())
                    } else {
                        logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                        throw error
                    }
                }
        )
    }

    suspend fun submitRiderCodSettlement(
        rider: DeliveryPartner,
        amountInr: Double,
        paymentMode: CodPaymentMode,
        referenceCode: String,
        orderIds: List<String>,
        notes: String
    ): Result<Unit> {
        val path = "cod_settlements"
        return try {
            requireUserId()
            val cleanEmail = rider.email.trim().lowercase()
            require(cleanEmail.isNotBlank()) { "Rider email missing." }
            require(amountInr > 0.0 && amountInr <= 500_000.0) { "Invalid COD settlement amount." }
            val cleanRef = referenceCode.trim().take(80)
            require(cleanRef.length >= 3) { "Enter UPI UTR number or office cash receipt code (min 3 characters)." }
            val cleanOrders = orderIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(25)
            require(cleanOrders.isNotEmpty()) { "No unsettled COD orders selected." }

            val docRef = db.collection("cod_settlements").document()
            docRef.set(
                mapOf(
                    "riderEmail" to cleanEmail,
                    "riderName" to rider.name.trim().take(80),
                    "amountInr" to amountInr,
                    "paymentMode" to paymentMode.name,
                    "referenceCode" to cleanRef,
                    "orderIds" to cleanOrders,
                    "status" to "PENDING_VERIFY",
                    "verifiedBy" to "",
                    "notes" to notes.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyCodSettlement(
        settlement: CodSettlement,
        approve: Boolean,
        notes: String = ""
    ): Result<Unit> {
        val path = "cod_settlements/${settlement.id}"
        return try {
            val uid = requireUserId()
            require(settlement.status == "PENDING_VERIFY") { "Settlement is already processed." }
            val batch = db.batch()
            val settleRef = db.collection("cod_settlements").document(settlement.id)
            val nextStatus = if (approve) "VERIFIED" else "REJECTED"
            val finalNote = notes.trim().ifBlank {
                if (approve) "Verified by Company Desk" else "Deposit mismatch — contact office"
            }.take(200)
            batch.update(
                settleRef,
                mapOf(
                    "status" to nextStatus,
                    "verifiedBy" to uid,
                    "notes" to finalNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve) {
                settlement.orderIds.take(25).forEach { orderId ->
                    val orderRef = db.collection("orders").document(orderId)
                    batch.update(
                        orderRef,
                        mapOf(
                            "codSettledToCompany" to true,
                            "codSettledAt" to FieldValue.serverTimestamp(),
                            "codSettlementRef" to settlement.referenceCode.take(80),
                            "codVerifiedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Category Pictures (public read for signed-in shoppers, CEO writes) ---

    fun observeCategorySettings(): Flow<List<CategorySetting>> = flow {
        val uid = requireUserId()
        val path = "category_settings"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategorySetting::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(emptyList())
                    } else {
                        logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                        throw error
                    }
                }
        )
    }

    suspend fun saveCategorySetting(
        categoryId: String,
        imageBase64: String,
        bannerNote: String = ""
    ): Result<Unit> {
        val cleanId = categoryId.trim().take(60)
        val path = "category_settings/$cleanId"
        return try {
            val uid = requireUserId()
            require(cleanId.isNotBlank()) { "Category ID missing." }
            val safeImg = imageBase64.trim().take(180_000)
            val docRef = db.collection("category_settings").document(cleanId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "imageBase64" to safeImg,
                        "bannerNote" to bannerNote.trim().take(160),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "categoryId" to cleanId,
                        "imageBase64" to safeImg,
                        "bannerNote" to bannerNote.trim().take(160),
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Staff-Only Customer Directory (strictly CEO & active company employees) ---

    fun observeAllCustomersForStaff(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<UserProfile> { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                            .thenBy { it.fullName.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    // --- Company Warehouse Pickup Hubs (CEO/Staff manage; Approved Riders read; NEVER visible to customers) ---

    fun observeWarehouses(): Flow<List<WarehouseHub>> = flow {
        val uid = requireUserId()
        val path = "warehouses"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WarehouseHub::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<WarehouseHub> { it.primary }
                            .thenByDescending { it.active }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveWarehouse(warehouse: WarehouseHub): Result<Unit> {
        val isCreate = warehouse.id.isBlank()
        val path = if (isCreate) "warehouses" else "warehouses/${warehouse.id}"
        return try {
            val uid = requireUserId()
            val cleanName = warehouse.name.trim().take(100)
            require(cleanName.length >= 2) { "Warehouse name must be at least 2 characters." }
            val cleanPhone = warehouse.phone.trim().take(20)
            require(cleanPhone.length >= 8 && cleanPhone.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit warehouse contact phone."
            }
            val cleanAddr = warehouse.addressLine.trim().take(260)
            require(cleanAddr.length >= 5) { "Enter full warehouse street / godown address (min 5 chars)." }
            val cleanCity = warehouse.city.trim().take(80)
            require(cleanCity.length >= 2) { "Enter warehouse city." }
            val cleanPin = warehouse.pincode.trim().take(12)
            require(cleanPin.length >= 4) { "Enter valid pincode." }

            if (isCreate) {
                val docRef = db.collection("warehouses").document()
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "managerName" to warehouse.managerName.trim().take(80),
                        "phone" to cleanPhone,
                        "addressLine" to cleanAddr,
                        "city" to cleanCity,
                        "state" to warehouse.state.trim().take(80),
                        "pincode" to cleanPin,
                        "mapQuery" to warehouse.mapQuery.trim().take(260),
                        "openingHours" to warehouse.openingHours.trim().ifBlank { "9 AM - 9 PM" }.take(80),
                        "primary" to warehouse.primary,
                        "active" to warehouse.active,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("warehouses").document(warehouse.id).update(
                    mapOf(
                        "name" to cleanName,
                        "managerName" to warehouse.managerName.trim().take(80),
                        "phone" to cleanPhone,
                        "addressLine" to cleanAddr,
                        "city" to cleanCity,
                        "state" to warehouse.state.trim().take(80),
                        "pincode" to cleanPin,
                        "mapQuery" to warehouse.mapQuery.trim().take(260),
                        "openingHours" to warehouse.openingHours.trim().ifBlank { "9 AM - 9 PM" }.take(80),
                        "primary" to warehouse.primary,
                        "active" to warehouse.active,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWarehouse(warehouseId: String): Result<Unit> {
        val path = "warehouses/$warehouseId"
        return try {
            requireUserId()
            require(warehouseId.isNotBlank()) { "Warehouse ID missing." }
            db.collection("warehouses").document(warehouseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Suppliers & Supplier Payment/Receipt Ledger (strictly CEO & active staff) ---

    fun observeSuppliers(): Flow<List<Supplier>> = flow {
        val uid = requireUserId()
        val path = "suppliers"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Supplier::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Supplier> { it.active }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveSupplier(supplier: Supplier): Result<Unit> {
        val isCreate = supplier.id.isBlank()
        val path = if (isCreate) "suppliers" else "suppliers/${supplier.id}"
        return try {
            val uid = requireUserId()
            val cleanName = supplier.name.trim().take(100)
            require(cleanName.length >= 2) { "Supplier / vendor name must be at least 2 characters." }
            val cleanPhone = supplier.phone.trim().take(20)
            require(cleanPhone.length >= 8 && cleanPhone.count { it.isDigit() } >= 10) {
                "Enter a valid 10-digit supplier phone number."
            }
            val cleanUpi = supplier.upiId.trim()
            if (cleanUpi.isNotEmpty()) {
                require(StorePaymentSettings.upiIdRegex.matches(cleanUpi)) {
                    "Enter a valid supplier UPI ID or leave blank."
                }
            }
            if (isCreate) {
                val docRef = db.collection("suppliers").document()
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "contactPerson" to supplier.contactPerson.trim().take(80),
                        "phone" to cleanPhone,
                        "email" to supplier.email.trim().take(120),
                        "upiId" to cleanUpi,
                        "gstNumber" to supplier.gstNumber.trim().uppercase().take(30),
                        "address" to supplier.address.trim().take(260),
                        "categoryNote" to supplier.categoryNote.trim().take(160),
                        "active" to supplier.active,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("suppliers").document(supplier.id).update(
                    mapOf(
                        "name" to cleanName,
                        "contactPerson" to supplier.contactPerson.trim().take(80),
                        "phone" to cleanPhone,
                        "email" to supplier.email.trim().take(120),
                        "upiId" to cleanUpi,
                        "gstNumber" to supplier.gstNumber.trim().uppercase().take(30),
                        "address" to supplier.address.trim().take(260),
                        "categoryNote" to supplier.categoryNote.trim().take(160),
                        "active" to supplier.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> {
        val path = "suppliers/$supplierId"
        return try {
            requireUserId()
            require(supplierId.isNotBlank()) { "Supplier ID missing." }
            db.collection("suppliers").document(supplierId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSupplierTransactions(): Flow<List<SupplierTransaction>> = flow {
        val uid = requireUserId()
        val path = "supplier_transactions"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SupplierTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createSupplierTransaction(
        supplier: Supplier,
        txnType: SupplierTransactionType,
        amountInr: Double,
        paymentMode: SupplierPaymentMode,
        referenceNo: String,
        notes: String
    ): Result<Unit> {
        val path = "supplier_transactions"
        return try {
            val uid = requireUserId()
            require(supplier.id.isNotBlank() && supplier.name.trim().length >= 2) {
                "Select a valid supplier."
            }
            require(amountInr > 0.0 && amountInr <= 100_000_000.0) {
                "Amount must be greater than ₹0."
            }
            val docRef = db.collection("supplier_transactions").document()
            docRef.set(
                mapOf(
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name.trim().take(100),
                    "txnType" to txnType.name,
                    "amountInr" to amountInr,
                    "paymentMode" to paymentMode.name,
                    "referenceNo" to referenceNo.trim().take(80),
                    "notes" to notes.trim().take(250),
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfAuthenticated(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
