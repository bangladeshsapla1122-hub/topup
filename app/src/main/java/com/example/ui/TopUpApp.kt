package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.BnStrings
import com.example.core.i18n.EnStrings
import com.example.core.i18n.LocalStrings
import com.example.core.util.LanguagePreferences
import com.example.data.model.UiState
import com.example.data.repository.ShopRepository
import com.example.ui.auth.AuthManager
import com.example.ui.auth.AuthScreen
import com.example.ui.components.LanguageTogglePill
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileBottomSheet
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class MainTab { STORE, ORDERS, WISHLIST, ALERTS, ADMIN }

@Composable
fun TopUpRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val langPrefs = remember(context) { LanguagePreferences(context) }
    val language by langPrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BN)

    val strings = if (language == AppLanguage.BN) BnStrings else EnStrings

    CompositionLocalProvider(LocalStrings provides strings) {
        var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }

        val toggleLanguage = {
            val next = language.toggled()
            scope.launch { langPrefs.setLanguage(next) }
            Unit
        }

        val user = currentUser
        if (user == null) {
            AuthScreen(
                language = language,
                onToggleLanguage = toggleLanguage,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedTopUpShell(
                    currentUserId = uid,
                    userEmail = user.email,
                    language = language,
                    onToggleLanguage = toggleLanguage
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTopUpShell(
    currentUserId: String,
    userEmail: String?,
    language: AppLanguage,
    onToggleLanguage: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ShopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShopViewModel(ShopRepository(db), currentUserId)
            }
        }
    )

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val inStockOnly by viewModel.inStockOnly.collectAsStateWithLifecycle()
    val wishlistIds by viewModel.wishlistProductIds.collectAsStateWithLifecycle()
    val cartLines by viewModel.cartLines.collectAsStateWithLifecycle()
    val cartBadgeCount by viewModel.cartBadgeCount.collectAsStateWithLifecycle()
    val appliedCoupon by viewModel.appliedCoupon.collectAsStateWithLifecycle()
    val userOrdersState by viewModel.userOrdersState.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()
    val filteredAdminOrders by viewModel.filteredAdminOrders.collectAsStateWithLifecycle()
    val selectedReportPeriod by viewModel.selectedReportPeriod.collectAsStateWithLifecycle()
    val adminUsersCount by viewModel.adminUsersCount.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val broadcastsState by viewModel.broadcastsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotifsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val selectedProductId by viewModel.selectedProductId.collectAsStateWithLifecycle()
    val selectedProductReviews by viewModel.selectedProductReviews.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.STORE) }
    var showCartScreen by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    if (showProfileSheet) {
        ProfileBottomSheet(
            userProfile = userProfile,
            userEmail = userEmail,
            isAdmin = viewModel.isAdmin,
            language = language,
            onSaveProfile = { name, phone, addr, langCode ->
                viewModel.saveUserProfile(name, phone, addr, langCode)
            },
            onSignOut = {
                AuthManager.signOut(credentialManager, scope)
            },
            onDismiss = { showProfileSheet = false }
        )
    }

    // Full-screen Cart / Checkout
    if (showCartScreen) {
        CartCheckoutScreen(
            language = language,
            cartLines = cartLines,
            appliedCoupon = appliedCoupon,
            userProfile = userProfile,
            onToggleLanguage = onToggleLanguage,
            onBack = { showCartScreen = false },
            onUpdateCartQty = { pid, qty -> viewModel.updateCartQuantity(pid, qty) },
            onApplyCoupon = { code -> viewModel.applyCouponCode(code) },
            onRemoveCoupon = { viewModel.removeCoupon() },
            onPlaceOrder = { name, phone, addr, zone, payMethod, instant, txId ->
                viewModel.placeOrder(name, phone, addr, zone, payMethod, instant, txId)
            },
            onOrderCompletedNavigateOrders = {
                showCartScreen = false
                viewModel.selectProductForDetail(null)
                currentTab = MainTab.ORDERS
            }
        )
        return
    }

    // Full-screen Product Detail
    val activeProduct = remember(productsState, selectedProductId) {
        val list = (productsState as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedProductId }
    }
    if (activeProduct != null) {
        ProductDetailScreen(
            product = activeProduct,
            language = language,
            savedInWishlist = wishlistIds.contains(activeProduct.id),
            reviewsState = selectedProductReviews,
            onToggleLanguage = onToggleLanguage,
            onBack = { viewModel.selectProductForDetail(null) },
            onToggleWishlist = { viewModel.toggleWishlist(activeProduct.id) },
            onAddToCart = { qty ->
                viewModel.addToCart(activeProduct.id, qty)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (language == AppLanguage.BN) "কার্টে যোগ করা হয়েছে" else "Added to cart"
                    )
                }
            },
            onBuyNow = { qty ->
                viewModel.addToCart(activeProduct.id, qty)
                viewModel.selectProductForDetail(null)
                showCartScreen = true
            },
            onSubmitReview = { rating, comment, photoB64 ->
                viewModel.submitReview(activeProduct, rating, comment, photoB64)
            }
        )
        return
    }

    val navItems = buildList {
        add(Triple(MainTab.STORE, strings.navStore, Icons.Default.Storefront))
        add(Triple(MainTab.ORDERS, strings.navOrders, Icons.Default.ReceiptLong))
        add(Triple(MainTab.WISHLIST, strings.navWishlist, Icons.Default.Favorite))
        add(Triple(MainTab.ALERTS, strings.navAlerts, Icons.Default.Notifications))
        if (viewModel.isAdmin) {
            add(Triple(MainTab.ADMIN, strings.navAdmin, Icons.Default.AdminPanelSettings))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                MainTab.STORE -> strings.appName
                                MainTab.ORDERS -> strings.ordersTitle
                                MainTab.WISHLIST -> strings.wishlistTitle
                                MainTab.ALERTS -> strings.alertsTitle
                                MainTab.ADMIN -> strings.adminTitle
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { showProfileSheet = true }) {
                            Icon(Icons.Default.Person, contentDescription = strings.profileTitle)
                        }
                    }
                )
            },
            floatingActionButton = {
                if (currentTab == MainTab.STORE || currentTab == MainTab.WISHLIST) {
                    ExtendedFloatingActionButton(
                        onClick = { showCartScreen = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("cart_fab")
                    ) {
                        BadgedBox(
                            badge = {
                                if (cartBadgeCount > 0) {
                                    Badge { Text("$cartBadgeCount") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = strings.cartTitle)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(strings.cartTitle.substringBefore(" "))
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(tab, icon, unreadNotifsCount, label)
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { TabIconWithBadge(tab, icon, unreadNotifsCount, label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.STORE -> StoreScreen(
                        language = language,
                        productsState = productsState,
                        filteredProducts = filteredProducts,
                        categories = categories,
                        selectedCategory = selectedCategory,
                        searchQuery = searchQuery,
                        sortOption = sortOption,
                        inStockOnly = inStockOnly,
                        wishlistIds = wishlistIds,
                        onSearchChange = viewModel::setSearchQuery,
                        onCategorySelected = viewModel::setSelectedCategory,
                        onSortChange = viewModel::setSortOption,
                        onInStockToggle = viewModel::setInStockOnly,
                        onToggleWishlist = viewModel::toggleWishlist,
                        onAddToCart = { prod, qty ->
                            viewModel.addToCart(prod.id, qty)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (language == AppLanguage.BN) "${prod.titleBn} কার্টে যোগ হয়েছে" else "Added ${prod.titleEn} to cart"
                                )
                            }
                        },
                        onOpenProduct = { prod -> viewModel.selectProductForDetail(prod.id) },
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.ORDERS -> OrdersScreen(
                        language = language,
                        ordersState = userOrdersState,
                        onCancelOrder = viewModel::cancelOrder,
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.WISHLIST -> WishlistScreen(
                        language = language,
                        productsState = productsState,
                        wishlistIds = wishlistIds,
                        onToggleWishlist = viewModel::toggleWishlist,
                        onAddToCart = { prod, qty -> viewModel.addToCart(prod.id, qty) },
                        onOpenProduct = { prod -> viewModel.selectProductForDetail(prod.id) },
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.ALERTS -> NotificationsScreen(
                        language = language,
                        notificationsState = notificationsState,
                        broadcastsState = broadcastsState,
                        onMarkRead = viewModel::markNotificationRead,
                        onMarkAllRead = viewModel::markAllNotificationsRead,
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.ADMIN -> AdminScreen(
                        language = language,
                        allOrdersState = adminOrdersState,
                        filteredOrders = filteredAdminOrders,
                        selectedPeriod = selectedReportPeriod,
                        productsState = productsState,
                        couponsState = couponsState,
                        customerCount = adminUsersCount,
                        onSelectPeriod = viewModel::setReportPeriod,
                        onUpdateOrderStatus = viewModel::updateOrderStatusAdmin,
                        onSeedCatalog = viewModel::seedStarterCatalog,
                        onSaveProduct = viewModel::saveProductAdmin,
                        onDeleteProduct = viewModel::deleteProductAdmin,
                        onSaveCoupon = viewModel::saveCouponAdmin,
                        onDeleteCoupon = viewModel::deleteCouponAdmin,
                        onPublishBroadcast = viewModel::publishBroadcastAdmin,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: MainTab,
    icon: ImageVector,
    unreadNotifsCount: Int,
    contentDescription: String
) {
    if (tab == MainTab.ALERTS && unreadNotifsCount > 0) {
        BadgedBox(badge = { Badge { Text("$unreadNotifsCount") } }) {
            Icon(icon, contentDescription = contentDescription)
        }
    } else {
        Icon(icon, contentDescription = contentDescription)
    }
}
