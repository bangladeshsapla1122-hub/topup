package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.data.model.BroadcastNotification
import com.example.data.model.CartItem
import com.example.data.model.Coupon
import com.example.data.model.DeliveryZone
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.ProductReview
import com.example.data.model.ProductSortOption
import com.example.data.model.ReportPeriod
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WishlistItem
import com.example.data.repository.ShopRepository
import com.google.firebase.Timestamp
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
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModel(
    private val repository: ShopRepository,
    val currentUserId: String
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("ALL")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _sortOption = MutableStateFlow(ProductSortOption.FEATURED)
    val sortOption: StateFlow<ProductSortOption> = _sortOption.asStateFlow()

    private val _inStockOnly = MutableStateFlow(false)
    val inStockOnly: StateFlow<Boolean> = _inStockOnly.asStateFlow()

    private val _selectedProductId = MutableStateFlow<String?>(null)
    val selectedProductId: StateFlow<String?> = _selectedProductId.asStateFlow()

    private val _appliedCoupon = MutableStateFlow<Coupon?>(null)
    val appliedCoupon: StateFlow<Coupon?> = _appliedCoupon.asStateFlow()

    private val _selectedReportPeriod = MutableStateFlow(ReportPeriod.LIFETIME)
    val selectedReportPeriod: StateFlow<ReportPeriod> = _selectedReportPeriod.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private fun <T> Flow<T>.toUiState(tag: String, fallbackMsg: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, fallbackMsg, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts()
            .toUiState("ShopVM", "Failed to load products")

    val filteredProducts: StateFlow<List<Product>> = combine(
        productsState,
        _searchQuery,
        _selectedCategory,
        _sortOption,
        _inStockOnly
    ) { state, query, category, sort, stockOnly ->
        val all = (state as? UiState.Success)?.data.orEmpty().filter { it.active || isAdmin }
        val q = query.trim().lowercase()
        val filtered = all.filter { p ->
            val matchesQuery = q.isEmpty() ||
                p.titleEn.lowercase().contains(q) ||
                p.titleBn.lowercase().contains(q) ||
                p.category.lowercase().contains(q)
            val matchesCat = category == "ALL" || p.category == category
            val matchesStock = !stockOnly || p.stockCount > 0L
            matchesQuery && matchesCat && matchesStock
        }
        when (sort) {
            ProductSortOption.FEATURED -> filtered
            ProductSortOption.PRICE_LOW_HIGH -> filtered.sortedBy { it.discountedPriceBdt }
            ProductSortOption.PRICE_HIGH_LOW -> filtered.sortedByDescending { it.discountedPriceBdt }
            ProductSortOption.TOP_RATED -> filtered.sortedByDescending { it.averageRating }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val categories: StateFlow<List<String>> = productsState.map { state ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        all.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val wishlistState: StateFlow<UiState<List<WishlistItem>>> =
        repository.observeWishlist(currentUserId)
            .toUiState("ShopVM", "Failed to load wishlist")

    val wishlistProductIds: StateFlow<Set<String>> = wishlistState.map { state ->
        (state as? UiState.Success)?.data?.map { it.productId }?.toSet() ?: emptySet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val cartState: StateFlow<UiState<List<CartItem>>> =
        repository.observeCart(currentUserId)
            .toUiState("ShopVM", "Failed to load cart")

    val cartLines: StateFlow<List<Pair<Product, Long>>> = combine(productsState, cartState) { pState, cState ->
        val prods = (pState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
        val items = (cState as? UiState.Success)?.data.orEmpty()
        items.mapNotNull { item ->
            val prod = prods[item.productId]
            if (prod != null && item.quantity > 0L) prod to item.quantity else null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cartBadgeCount: StateFlow<Int> = cartLines.map { lines ->
        lines.sumOf { it.second.toInt() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val userOrdersState: StateFlow<UiState<List<Order>>> =
        repository.observeUserOrders(currentUserId)
            .toUiState("ShopVM", "Failed to load orders")

    val adminOrdersState: StateFlow<UiState<List<Order>>> =
        if (isAdmin) {
            repository.observeAllOrdersAdmin()
                .toUiState("ShopVM", "Failed to load all orders")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminUsersCount: StateFlow<Int> =
        if (isAdmin) {
            repository.observeAllUsersCountAdmin()
                .catch { emit(1) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 1)
        } else {
            MutableStateFlow(0)
        }

    val couponsState: StateFlow<UiState<List<Coupon>>> =
        repository.observeCoupons()
            .toUiState("ShopVM", "Failed to load coupons")

    val broadcastsState: StateFlow<UiState<List<BroadcastNotification>>> =
        repository.observeBroadcasts()
            .toUiState("ShopVM", "Failed to load announcements")

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        repository.observeUserNotifications(currentUserId)
            .toUiState("ShopVM", "Failed to load notifications")

    val unreadNotificationsCount: StateFlow<Int> = notificationsState.map { state ->
        (state as? UiState.Success)?.data?.count { !it.read } ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val userProfileState: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val selectedProductReviews: StateFlow<UiState<List<ProductReview>>> =
        _selectedProductId.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeReviews(pid).map<List<ProductReview>, UiState<List<ProductReview>>> {
                    UiState.Success(it)
                }.catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load reviews"))
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val filteredAdminOrders: StateFlow<List<Order>> = combine(
        adminOrdersState,
        _selectedReportPeriod
    ) { state, period ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        filterOrdersByPeriod(all, period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(AppLanguage.BN.code)
            if (isAdmin) {
                repository.seedStarterCatalogAdmin()
            }
        }
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSelectedCategory(cat: String) { _selectedCategory.value = cat }
    fun setSortOption(opt: ProductSortOption) { _sortOption.value = opt }
    fun setInStockOnly(only: Boolean) { _inStockOnly.value = only }
    fun selectProductForDetail(productId: String?) { _selectedProductId.value = productId }
    fun setReportPeriod(period: ReportPeriod) { _selectedReportPeriod.value = period }
    fun clearActionMessage() { _actionMessage.value = null }

    fun toggleWishlist(productId: String) {
        val saved = wishlistProductIds.value.contains(productId)
        viewModelScope.launch {
            val res = repository.toggleWishlist(productId, saved)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun updateCartQuantity(productId: String, newQty: Long) {
        viewModelScope.launch {
            val res = repository.setCartQuantity(productId, newQty)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun addToCart(productId: String, qtyToAdd: Long) {
        val existingQty = cartLines.value.firstOrNull { it.first.id == productId }?.second ?: 0L
        updateCartQuantity(productId, existingQty + qtyToAdd)
    }

    fun applyCouponCode(rawCode: String): Boolean {
        val code = rawCode.trim().uppercase()
        val coupons = (couponsState.value as? UiState.Success)?.data.orEmpty()
        val subtotal = cartLines.value.sumOf { (p, q) -> p.discountedPriceBdt * q }
        val match = coupons.firstOrNull { it.code.equals(code, ignoreCase = true) && it.active }
        return if (match != null && subtotal >= match.minOrderBdt) {
            _appliedCoupon.value = match
            true
        } else {
            false
        }
    }

    fun removeCoupon() { _appliedCoupon.value = null }

    suspend fun placeOrder(
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        deliveryZone: DeliveryZone,
        paymentMethod: PaymentMethod,
        instantGatewayPaid: Boolean,
        transactionId: String?
    ): Result<Order> {
        val lines = cartLines.value
        val result = repository.placeOrder(
            customerName = customerName,
            customerPhone = customerPhone,
            deliveryAddress = deliveryAddress,
            deliveryZone = deliveryZone,
            cartLines = lines,
            coupon = _appliedCoupon.value,
            paymentMethod = paymentMethod,
            instantGatewayPaid = instantGatewayPaid,
            transactionId = transactionId
        )
        if (result.isSuccess) {
            _appliedCoupon.value = null
            repository.updateUserProfile(
                displayName = customerName,
                phone = customerPhone,
                defaultAddress = deliveryAddress,
                preferredLanguageCode = userProfileState.value?.preferredLanguage ?: AppLanguage.BN.code
            )
        }
        return result
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            val res = repository.cancelPendingOrder(orderId)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    suspend fun submitReview(
        product: Product,
        rating: Long,
        comment: String,
        photoBase64: String?
    ): Result<Unit> {
        val orders = (userOrdersState.value as? UiState.Success)?.data.orEmpty()
        val hasBought = orders.any { o ->
            o.status != OrderStatus.CANCELLED.name && o.items.any { it.productId == product.id }
        }
        return repository.submitReview(product, rating, comment, photoBase64, hasBought)
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { repository.markNotificationRead(notifId) }
    }

    fun markAllNotificationsRead() {
        val list = (notificationsState.value as? UiState.Success)?.data.orEmpty().filter { !it.read }
        viewModelScope.launch {
            list.forEach { repository.markNotificationRead(it.id) }
        }
    }

    fun saveUserProfile(name: String, phone: String, address: String, langCode: String) {
        viewModelScope.launch {
            val res = repository.updateUserProfile(name, phone, address, langCode)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    // Admin actions
    fun seedStarterCatalog() {
        viewModelScope.launch {
            val res = repository.seedStarterCatalogAdmin()
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateOrderStatusAdmin(order: Order, status: OrderStatus, paymentStatus: PaymentStatus) {
        viewModelScope.launch {
            val res = repository.updateOrderStatusAdmin(order, status, paymentStatus)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveProductAdmin(product: Product) {
        viewModelScope.launch {
            val res = repository.saveProductAdmin(product)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteProductAdmin(productId: String) {
        viewModelScope.launch {
            val res = repository.deleteProductAdmin(productId)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveCouponAdmin(coupon: Coupon) {
        viewModelScope.launch {
            val res = repository.saveCouponAdmin(coupon)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteCouponAdmin(code: String) {
        viewModelScope.launch {
            val res = repository.deleteCouponAdmin(code)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun publishBroadcastAdmin(titleEn: String, titleBn: String, bodyEn: String, bodyBn: String, type: String) {
        viewModelScope.launch {
            val res = repository.publishBroadcastAdmin(titleEn, titleBn, bodyEn, bodyBn, type)
            if (res.isFailure) _actionMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    private fun filterOrdersByPeriod(orders: List<Order>, period: ReportPeriod): List<Order> {
        if (period == ReportPeriod.LIFETIME) return orders
        val cal = Calendar.getInstance()
        when (period) {
            ReportPeriod.DAILY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            ReportPeriod.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, -7)
            ReportPeriod.MONTHLY -> cal.add(Calendar.MONTH, -1)
            ReportPeriod.YEARLY -> cal.add(Calendar.YEAR, -1)
            ReportPeriod.LIFETIME -> {}
        }
        val cutoffMs = cal.timeInMillis
        return orders.filter { order ->
            val orderMs = (order.createdAt ?: Timestamp.now()).toDate().time
            orderMs >= cutoffMs
        }
    }
}
