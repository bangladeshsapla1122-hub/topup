package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.util.OperationType
import com.example.core.util.handleFirestoreError
import com.example.data.model.BroadcastNotification
import com.example.data.model.CartItem
import com.example.data.model.Coupon
import com.example.data.model.DeliveryZone
import com.example.data.model.Order
import com.example.data.model.OrderLineItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.ProductReview
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WishlistItem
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
import java.util.UUID

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val ADMIN_EMAIL = "bangladeshsapla1122@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String? = null): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    fun observeProducts(): Flow<List<Product>> =
        db.collection("products")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<Product> { it.featured }.thenByDescending { it.createdAt ?: Timestamp(0, 0) })
            }
            .logFirestoreErrors(OperationType.LIST, "products")

    fun observeReviews(productId: String): Flow<List<ProductReview>> =
        db.collection("products").document(productId).collection("reviews")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ProductReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "products/$productId/reviews")

    fun observeWishlist(userId: String): Flow<List<WishlistItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/wishlist"
        emitAll(
            db.collection("users").document(uid).collection("wishlist")
                .snapshots()
                .map { it.toObjects(WishlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/cart"
        emitAll(
            db.collection("users").document(uid).collection("cart")
                .snapshots()
                .map { it.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeUserOrders(userId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        emitAll(
            db.collection("orders")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.serialIndex }
                }
                .logFirestoreErrors(OperationType.LIST, "orders", uid)
        )
    }

    fun observeAllOrdersAdmin(): Flow<List<Order>> =
        db.collection("orders")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.serialIndex }
            }
            .logFirestoreErrors(OperationType.LIST, "orders")

    fun observeAllUsersCountAdmin(): Flow<Int> =
        db.collection("users")
            .snapshots()
            .map { it.size() }
            .logFirestoreErrors(OperationType.LIST, "users")

    fun observeCoupons(): Flow<List<Coupon>> =
        db.collection("coupons")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Coupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "coupons")

    fun observeBroadcasts(): Flow<List<BroadcastNotification>> =
        db.collection("broadcasts")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(BroadcastNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "broadcasts")

    fun observeUserNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(preferredLanguageCode: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/${user.uid}"
        return try {
            val ref = db.collection("users").document(user.uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to (user.displayName?.take(80)?.ifBlank { "Shopper" } ?: "Shopper"),
                    "email" to (user.email?.take(120) ?: ""),
                    "phone" to "",
                    "defaultAddress" to "",
                    "preferredLanguage" to preferredLanguageCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        phone: String,
        defaultAddress: String,
        preferredLanguageCode: String
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.trim().ifBlank { "Shopper" }.take(80),
                    "phone" to phone.trim().take(30),
                    "defaultAddress" to defaultAddress.trim().take(300),
                    "preferredLanguage" to preferredLanguageCode,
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

    suspend fun toggleWishlist(productId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/unknown/wishlist/$productId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/wishlist/$productId"
            val ref = db.collection("users").document(uid).collection("wishlist").document(productId)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "productId" to productId,
                        "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun setCartQuantity(productId: String, quantity: Long): Result<Unit> {
        var path = "users/unknown/cart/$productId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/cart/$productId"
            val ref = db.collection("users").document(uid).collection("cart").document(productId)
            if (quantity <= 0L) {
                ref.delete().await()
            } else {
                val clamped = quantity.coerceIn(1L, 99L)
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(
                        mapOf(
                            "quantity" to clamped,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.set(
                        mapOf(
                            "productId" to productId,
                            "quantity" to clamped,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        deliveryZone: DeliveryZone,
        cartLines: List<Pair<Product, Long>>,
        coupon: Coupon?,
        paymentMethod: PaymentMethod,
        instantGatewayPaid: Boolean,
        transactionId: String?
    ): Result<Order> {
        var path = "orders"
        return try {
            val uid = requireUserId()
            require(cartLines.isNotEmpty()) { "Cart is empty" }
            require(customerName.trim().length >= 2) { "Name too short" }
            require(customerPhone.trim().length >= 6) { "Phone invalid" }
            require(deliveryAddress.trim().length >= 5) { "Address too short" }

            val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "orders/$orderId"
            val counterRef = db.collection("counters").document("orders")
            val orderRef = db.collection("orders").document(orderId)

            val lineItems = cartLines.map { (product, qty) ->
                val unit = product.discountedPriceBdt
                OrderLineItem(
                    productId = product.id,
                    titleEn = product.titleEn,
                    titleBn = product.titleBn,
                    unitPriceBdt = unit,
                    quantity = qty,
                    lineTotalBdt = unit * qty,
                    imageFrame = product.imageFrames.firstOrNull() ?: ""
                )
            }
            val subtotal = lineItems.sumOf { it.lineTotalBdt }
            val discount = coupon?.computeDiscount(subtotal) ?: 0L
            val deliveryFee = deliveryZone.feeBdt
            val grandTotal = (subtotal - discount + deliveryFee).coerceAtLeast(1L)

            val paymentStatus = when {
                paymentMethod == PaymentMethod.COD -> PaymentStatus.UNPAID
                instantGatewayPaid -> PaymentStatus.PAID
                else -> PaymentStatus.PENDING_VERIFICATION
            }

            val createdSerial = db.runTransaction { tx ->
                // 1. All reads before writes
                val counterSnap = tx.get(counterRef)
                val productSnaps = cartLines.map { (product, qty) ->
                    val ref = db.collection("products").document(product.id)
                    Triple(ref, tx.get(ref), qty)
                }

                val nextSerial = if (counterSnap.exists()) {
                    (counterSnap.getLong("lastSerial") ?: 0L) + 1L
                } else {
                    1L
                }
                val serialStr = "#${nextSerial.toString().padStart(4, '0')}"

                // 2. Writes
                if (counterSnap.exists()) {
                    tx.update(
                        counterRef,
                        mapOf(
                            "lastSerial" to nextSerial,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        counterRef,
                        mapOf(
                            "lastSerial" to 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val orderPayload = mapOf(
                    "userId" to uid,
                    "serialIndex" to nextSerial,
                    "serialNumber" to serialStr,
                    "customerName" to customerName.trim().take(80),
                    "customerPhone" to customerPhone.trim().take(25),
                    "deliveryAddress" to deliveryAddress.trim().take(300),
                    "deliveryZone" to deliveryZone.name,
                    "items" to lineItems.map { it.toMap() },
                    "subtotalBdt" to subtotal,
                    "deliveryChargeBdt" to deliveryFee,
                    "discountBdt" to discount,
                    "promoCode" to coupon?.code?.take(30),
                    "totalBdt" to grandTotal,
                    "paymentMethod" to paymentMethod.name,
                    "paymentStatus" to paymentStatus.name,
                    "transactionId" to transactionId?.trim()?.ifBlank { null }?.take(60),
                    "status" to OrderStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                tx.set(orderRef, orderPayload)

                productSnaps.forEach { (prodRef, snap, qty) ->
                    if (snap.exists()) {
                        val currentStock = snap.getLong("stockCount") ?: 0L
                        val currentSold = snap.getLong("soldCount") ?: 0L
                        val nextStock = (currentStock - qty).coerceAtLeast(0L)
                        if (nextStock < currentStock) {
                            tx.update(
                                prodRef,
                                mapOf(
                                    "stockCount" to nextStock,
                                    "soldCount" to (currentSold + qty),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
                nextSerial to serialStr
            }.await()

            // Clear user's cart & save default profile details + order alert
            val cartSnap = db.collection("users").document(uid).collection("cart").get().await()
            val postBatch = db.batch()
            cartSnap.documents.forEach { doc -> postBatch.delete(doc.reference) }
            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            postBatch.set(
                notifRef,
                mapOf(
                    "userId" to uid,
                    "titleEn" to "Order ${createdSerial.second} Placed",
                    "titleBn" to "অর্ডার ${createdSerial.second} গৃহীত হয়েছে",
                    "bodyEn" to "Thank you ${customerName.trim()}! Total BDT $grandTotal via ${paymentMethod.name}.",
                    "bodyBn" to "ধন্যবাদ ${customerName.trim()}! মোট বিল ৳$grandTotal (${paymentMethod.name})।",
                    "type" to "ORDER_UPDATE",
                    "orderSerial" to createdSerial.second,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            postBatch.commit().await()

            val createdOrder = Order(
                id = orderId,
                userId = uid,
                serialIndex = createdSerial.first,
                serialNumber = createdSerial.second,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                deliveryAddress = deliveryAddress.trim(),
                deliveryZone = deliveryZone.name,
                items = lineItems,
                subtotalBdt = subtotal,
                deliveryChargeBdt = deliveryFee,
                discountBdt = discount,
                promoCode = coupon?.code,
                totalBdt = grandTotal,
                paymentMethod = paymentMethod.name,
                paymentStatus = paymentStatus.name,
                transactionId = transactionId?.trim()?.ifBlank { null },
                status = OrderStatus.PENDING.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            Result.success(createdOrder)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPendingOrder(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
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

    suspend fun submitReview(
        product: Product,
        rating: Long,
        comment: String,
        photoBase64: String?,
        verifiedPurchase: Boolean
    ): Result<Unit> {
        val path = "products/${product.id}/reviews"
        return try {
            val uid = requireUserId()
            val userName = auth.currentUser?.displayName?.take(80)?.ifBlank { "Customer" } ?: "Customer"
            val cleanComment = comment.trim().take(1000)
            require(cleanComment.isNotBlank()) { "Review comment cannot be empty" }

            val prodRef = db.collection("products").document(product.id)
            val reviewRef = prodRef.collection("reviews").document()

            db.runTransaction { tx ->
                val prodSnap = tx.get(prodRef)
                val oldCount = prodSnap.getLong("reviewCount") ?: 0L
                val oldAvg = prodSnap.getDouble("averageRating") ?: 0.0
                val newCount = oldCount + 1L
                val newAvg = ((oldAvg * oldCount) + rating) / newCount.toDouble()

                val reviewPayload = mapOf(
                    "userId" to uid,
                    "userName" to userName,
                    "productId" to product.id,
                    "rating" to rating.coerceIn(1L, 5L),
                    "comment" to cleanComment,
                    "verifiedPurchase" to verifiedPurchase,
                    "photoBase64" to photoBase64?.takeIf { it.isNotBlank() && it.length <= 190_000 },
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                tx.set(reviewRef, reviewPayload)
                tx.update(
                    prodRef,
                    mapOf(
                        "averageRating" to ((newAvg * 10.0).toLong() / 10.0),
                        "reviewCount" to newCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notifId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notifId"
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN OPERATIONS ---

    suspend fun seedStarterCatalogAdmin(): Result<Unit> {
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            val existingProds = db.collection("products").limit(1).get().await()
            val batch = db.batch()
            if (existingProds.isEmpty) {
                CatalogSeeder.starterProducts().forEach { (id, payload) ->
                    batch.set(db.collection("products").document(id), payload)
                }
            }
            val existingCoupons = db.collection("coupons").limit(1).get().await()
            if (existingCoupons.isEmpty) {
                CatalogSeeder.starterCoupons().forEach { (code, payload) ->
                    batch.set(db.collection("coupons").document(code), payload)
                }
            }
            val existingBroadcasts = db.collection("broadcasts").limit(1).get().await()
            if (existingBroadcasts.isEmpty) {
                val (bId, bPayload) = CatalogSeeder.starterBroadcast()
                batch.set(db.collection("broadcasts").document(bId), bPayload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatusAdmin(
        order: Order,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            val batch = db.batch()
            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "status" to newStatus.name,
                    "paymentStatus" to newPaymentStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(order.userId).collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "userId" to order.userId,
                    "titleEn" to "Order ${order.serialNumber} -> ${newStatus.name}",
                    "titleBn" to "অর্ডার ${order.serialNumber} আপডেট",
                    "bodyEn" to "Your order ${order.serialNumber} status is now ${newStatus.name} (Payment: ${newPaymentStatus.name}).",
                    "bodyBn" to "আপনার অর্ডার ${order.serialNumber} এখন '${newStatus.name}' পর্যায়ে রয়েছে।",
                    "type" to "ORDER_UPDATE",
                    "orderSerial" to order.serialNumber,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProductAdmin(product: Product): Result<Unit> {
        val isNew = product.id.isBlank()
        val prodId = if (isNew) "prod_${UUID.randomUUID().toString().replace("-", "").take(12)}" else product.id
        val path = "products/$prodId"
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            val docRef = db.collection("products").document(prodId)
            val frames = product.imageFrames.filter { it.isNotBlank() }.ifEmpty { listOf("res://img_hero_banner") }
            if (isNew) {
                docRef.set(
                    mapOf(
                        "titleEn" to product.titleEn.trim().take(140),
                        "titleBn" to product.titleBn.trim().ifBlank { product.titleEn.trim() }.take(140),
                        "descriptionEn" to product.descriptionEn.trim().take(2000),
                        "descriptionBn" to product.descriptionBn.trim().ifBlank { product.descriptionEn.trim() }.take(2000),
                        "category" to product.category.trim().ifBlank { "Electronics" }.take(60),
                        "priceBdt" to product.priceBdt.coerceAtLeast(1L),
                        "discountPercent" to product.discountPercent.coerceIn(0L, 95L),
                        "stockCount" to product.stockCount.coerceAtLeast(0L),
                        "imageFrames" to frames.take(10),
                        "prosEn" to product.prosEn.take(10),
                        "prosBn" to product.prosBn.take(10),
                        "consEn" to product.consEn.take(10),
                        "consBn" to product.consBn.take(10),
                        "averageRating" to product.averageRating.coerceIn(0.0, 5.0),
                        "reviewCount" to product.reviewCount.coerceAtLeast(0L),
                        "soldCount" to product.soldCount.coerceAtLeast(0L),
                        "featured" to product.featured,
                        "active" to product.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "titleEn" to product.titleEn.trim().take(140),
                        "titleBn" to product.titleBn.trim().ifBlank { product.titleEn.trim() }.take(140),
                        "descriptionEn" to product.descriptionEn.trim().take(2000),
                        "descriptionBn" to product.descriptionBn.trim().ifBlank { product.descriptionEn.trim() }.take(2000),
                        "category" to product.category.trim().ifBlank { "Electronics" }.take(60),
                        "priceBdt" to product.priceBdt.coerceAtLeast(1L),
                        "discountPercent" to product.discountPercent.coerceIn(0L, 95L),
                        "stockCount" to product.stockCount.coerceAtLeast(0L),
                        "imageFrames" to frames.take(10),
                        "prosEn" to product.prosEn.take(10),
                        "prosBn" to product.prosBn.take(10),
                        "consEn" to product.consEn.take(10),
                        "consBn" to product.consBn.take(10),
                        "featured" to product.featured,
                        "active" to product.active,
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

    suspend fun deleteProductAdmin(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCouponAdmin(coupon: Coupon): Result<Unit> {
        val code = coupon.code.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(30)
        val path = "coupons/$code"
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            require(code.length >= 2) { "Coupon code too short" }
            val ref = db.collection("coupons").document(code)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "discountType" to coupon.discountType,
                        "discountValue" to coupon.discountValue.coerceAtLeast(1L),
                        "minOrderBdt" to coupon.minOrderBdt.coerceAtLeast(0L),
                        "active" to coupon.active,
                        "descriptionEn" to coupon.descriptionEn.trim().take(140),
                        "descriptionBn" to coupon.descriptionBn.trim().take(140),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "code" to code,
                        "discountType" to coupon.discountType,
                        "discountValue" to coupon.discountValue.coerceAtLeast(1L),
                        "minOrderBdt" to coupon.minOrderBdt.coerceAtLeast(0L),
                        "active" to coupon.active,
                        "descriptionEn" to coupon.descriptionEn.trim().take(140),
                        "descriptionBn" to coupon.descriptionBn.trim().take(140),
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

    suspend fun deleteCouponAdmin(code: String): Result<Unit> {
        val path = "coupons/$code"
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            db.collection("coupons").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishBroadcastAdmin(
        titleEn: String,
        titleBn: String,
        bodyEn: String,
        bodyBn: String,
        type: String
    ): Result<Unit> {
        val path = "broadcasts"
        return try {
            require(isCurrentUserAdmin()) { "Admin access required" }
            db.collection("broadcasts").document().set(
                mapOf(
                    "titleEn" to titleEn.trim().take(120),
                    "titleBn" to titleBn.trim().ifBlank { titleEn.trim() }.take(120),
                    "bodyEn" to bodyEn.trim().take(400),
                    "bodyBn" to bodyBn.trim().ifBlank { bodyEn.trim() }.take(400),
                    "type" to type,
                    "createdAt" to FieldValue.serverTimestamp()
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
}
