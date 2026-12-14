package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminSecurityConfig
import com.example.model.CartItem
import com.example.model.ClokartCatalog
import com.example.model.FOUNDER_EMAIL
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.Product
import com.example.model.UserProfile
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
import java.security.MessageDigest
import java.security.SecureRandom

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
            val docRef = db.collection("users").document(signedInUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to profile.fullName.trim().take(100),
                        "email" to (profile.email.ifBlank { auth.currentUser?.email ?: "" }).trim().take(120),
                        "phone" to profile.phone.trim().take(20),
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
            require(order.items.isNotEmpty() && order.items.size <= 30) { "Order must contain 1–30 items." }
            require(order.customerPhone.trim().length in 5..20) { "Valid phone number is required." }
            require(order.shippingAddress.trim().length in 5..400) { "Complete delivery address is required." }

            val orderRef = db.collection("orders").document()
            val batch = db.batch()
            val payload = mapOf(
                "userId" to uid,
                "customerName" to order.customerName.trim().take(100),
                "customerPhone" to order.customerPhone.trim().take(20),
                "shippingAddress" to order.shippingAddress.trim().take(400),
                "paymentMethod" to order.paymentMethod,
                "paymentStatus" to order.paymentStatus,
                "paymentRef" to order.paymentRef.take(80),
                "subtotalInr" to order.subtotalInr,
                "deliveryFeeInr" to order.deliveryFeeInr,
                "totalInr" to order.totalInr,
                "status" to OrderStatus.PLACED.name,
                "trackingNote" to order.trackingNote.ifBlank { "Order confirmed by Clokart" }.take(250),
                "items" to order.items.map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(orderRef, payload)
            cartItemIds.forEach { cartId ->
                val cartDoc = db.collection("users").document(uid).collection("cart").document(cartId)
                batch.delete(cartDoc)
            }
            batch.commit().await()
            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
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

    suspend fun cancelCustomerOrder(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "trackingNote" to "Cancelled by customer before packing",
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
            require(rawPassword.length >= 6) { "Security password must be at least 6 characters." }
            val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val saltHex = saltBytes.toHexString()
            val hashHex = sha256Hex("$saltHex:$cleanEmail:$rawPassword")

            val docRef = db.collection("admin_config").document("security")
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "ceoEmail" to cleanEmail,
                        "saltHex" to saltHex,
                        "passwordHashHex" to hashHex,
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
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(
                AdminSecurityConfig(
                    id = "security",
                    ceoEmail = cleanEmail,
                    saltHex = saltHex,
                    passwordHashHex = hashHex,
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

    fun verifyAdminPasscode(
        enteredEmail: String,
        enteredPassword: String,
        config: AdminSecurityConfig
    ): Boolean {
        val normalizedEmail = enteredEmail.trim().lowercase()
        if (normalizedEmail != config.ceoEmail.trim().lowercase()) return false
        val candidateHash = sha256Hex("${config.saltHex}:$normalizedEmail:$enteredPassword")
        return MessageDigest.isEqual(
            candidateHash.toByteArray(Charsets.UTF_8),
            config.passwordHashHex.toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.toHexString()
    }

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02x".format(it) }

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
