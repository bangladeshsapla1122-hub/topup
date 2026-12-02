package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.core.util.ImageCompressionHelper
import com.example.core.util.WhatsAppHelper
import com.example.data.model.Product
import com.example.data.model.ProductReview
import com.example.data.model.UiState
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.ProductImageView
import com.example.ui.components.QuantityStepper
import com.example.ui.components.ZoomableImageGalleryDialog
import com.example.ui.theme.ConsAmber
import com.example.ui.theme.ConsBg
import com.example.ui.theme.DiscountCrimson
import com.example.ui.theme.ProsBg
import com.example.ui.theme.ProsGreen
import com.example.ui.theme.StarGold
import com.example.ui.theme.WhatsAppGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    product: Product,
    language: AppLanguage,
    savedInWishlist: Boolean,
    reviewsState: UiState<List<ProductReview>>,
    onToggleLanguage: () -> Unit,
    onBack: () -> Unit,
    onToggleWishlist: () -> Unit,
    onAddToCart: (Long) -> Unit,
    onBuyNow: (Long) -> Unit,
    onSubmitReview: suspend (Long, String, String?) -> Result<Unit>
) {
    BackHandler { onBack() }

    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val frames = product.imageFrames.ifEmpty { listOf("res://img_hero_banner") }
    val pagerState = rememberPagerState { frames.size }
    var quantity by remember(product.id) { mutableIntStateOf(1) }
    var showZoomDialog by remember { mutableStateOf(false) }
    var showReviewSheet by remember { mutableStateOf(false) }

    val unitPrice = product.discountedPriceBdt
    val dynamicTotal = unitPrice * quantity

    if (showZoomDialog) {
        ZoomableImageGalleryDialog(
            frames = frames,
            initialPage = pagerState.currentPage,
            title = product.localizedTitle(language),
            onDismiss = { showZoomDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = product.localizedTitle(language),
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                    IconButton(onClick = onToggleWishlist) {
                        Icon(
                            imageVector = if (savedInWishlist) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = strings.wishlistTitle,
                            tint = if (savedInWishlist) DiscountCrimson else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                WhatsAppHelper.openProductInquiry(context, product, quantity, language)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("detail_whatsapp_button")
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.whatsappOrderNow, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { WhatsAppHelper.dialStore(context) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = strings.callNow, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onAddToCart(quantity.toLong()) },
                            enabled = product.stockCount > 0L,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_add_to_cart_button")
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addToCart)
                        }
                        Button(
                            onClick = { onBuyNow(quantity.toLong()) },
                            enabled = product.stockCount > 0L,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("detail_buy_now_button")
                        ) {
                            Text("${strings.buyNow} • ${strings.currencySymbol}$dynamicTotal")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // Multi-Frame Gallery
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            ) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    ProductImageView(
                        frameSpec = frames[page],
                        contentDescription = product.localizedTitle(language),
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { showZoomDialog = true }
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .clickable { showZoomDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${pagerState.currentPage + 1}/${frames.size} • ${strings.zoomHint}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (product.discountPercent > 0L) {
                    Surface(
                        color = DiscountCrimson,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "-${product.discountPercent}% ${strings.offTag}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Frame Thumbnails
            if (frames.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    frames.forEachIndexed { idx, frame ->
                        val selected = idx == pagerState.currentPage
                        ProductImageView(
                            frameSpec = frame,
                            contentDescription = "Frame ${idx + 1}",
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                // Price, Rating & Stock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = product.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = StarGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${product.averageRating} (${product.reviewCount})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = product.localizedTitle(language),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${strings.currencySymbol}$dynamicTotal",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (product.discountPercent > 0L) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${strings.currencySymbol}${product.priceBdt * quantity}",
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = when {
                            product.stockCount <= 0L -> strings.outOfStock
                            product.stockCount <= 5L -> "${strings.lowStock} (${product.stockCount})"
                            else -> "${strings.inStock} (${product.stockCount})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (product.stockCount > 0L) ProsGreen else DiscountCrimson
                    )
                }

                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(strings.qtyLabel, style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${strings.totalPriceLabel}: ${strings.currencySymbol}$dynamicTotal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        QuantityStepper(
                            quantity = quantity,
                            onDecrease = { if (quantity > 1) quantity-- },
                            onIncrease = {
                                val max = product.stockCount.toInt().coerceAtLeast(1)
                                if (quantity < max) quantity++
                            }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(strings.descriptionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = product.localizedDescription(language),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Honest Product Insights (Pros & Cons / ভালো-মন্দ দিক)
                val pros = product.localizedPros(language)
                val cons = product.localizedCons(language)
                if (pros.isNotEmpty() || cons.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = strings.honestInsightsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    if (pros.isNotEmpty()) {
                        Surface(
                            color = ProsBg,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = strings.prosTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ProsGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                pros.forEach { pro ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = ProsGreen,
                                            modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(pro, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF14532D))
                                    }
                                }
                            }
                        }
                    }
                    if (cons.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = ConsBg,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = strings.consTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ConsAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                cons.forEach { con ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = null,
                                            tint = ConsAmber,
                                            modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(con, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF78350F))
                                    }
                                }
                            }
                        }
                    }
                }

                // Customer Reviews & Photos
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.reviewsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showReviewSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("write_review_button")
                    ) {
                        Text(strings.writeReview)
                    }
                }
                Spacer(Modifier.height(10.dp))

                when (reviewsState) {
                    is UiState.Loading -> Text("...", style = MaterialTheme.typography.bodySmall)
                    is UiState.Error -> Text(reviewsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        if (reviewsState.data.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.noReviewsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            reviewsState.data.forEach { review ->
                                ReviewCard(review = review, verifiedLabel = strings.verifiedBuyer)
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showReviewSheet) {
        WriteReviewBottomSheet(
            onDismiss = { showReviewSheet = false },
            onSubmit = { rating, comment, photoB64 ->
                scope.launch {
                    val res = onSubmitReview(rating, comment, photoB64)
                    if (res.isSuccess) showReviewSheet = false
                }
            }
        )
    }
}

@Composable
private fun ReviewCard(review: ProductReview, verifiedLabel: String) {
    val decodedBitmap = remember(review.photoBase64) {
        review.photoBase64?.let { ImageCompressionHelper.decodeBase64ToBitmap(it) }
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(review.userName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (review.verifiedPurchase) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = verifiedLabel,
                            tint = ProsGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row {
                    repeat(5) { idx ->
                        Icon(
                            imageVector = if (idx < review.rating) Icons.Default.Star else Icons.Default.StarOutline,
                            contentDescription = null,
                            tint = StarGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(review.comment, style = MaterialTheme.typography.bodyMedium)
            if (decodedBitmap != null) {
                Spacer(Modifier.height(10.dp))
                Image(
                    bitmap = decodedBitmap.asImageBitmap(),
                    contentDescription = "Customer uploaded product photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(110.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WriteReviewBottomSheet(
    onDismiss: () -> Unit,
    onSubmit: (Long, String, String?) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                photoBase64 = ImageCompressionHelper.uriToCompressedBase64(context, uri)
            }
        }
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Text(strings.writeReview, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { star ->
                    IconButton(onClick = { rating = star }) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarOutline,
                            contentDescription = "$star stars",
                            tint = StarGold,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                placeholder = { Text(strings.reviewPlaceholder) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoBase64 == null) strings.attachPhoto else strings.changePhoto)
                }
                val preview = remember(photoBase64) {
                    photoBase64?.let { ImageCompressionHelper.decodeBase64ToBitmap(it) }
                }
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Selected review photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSubmit(rating.toLong(), comment, photoBase64) },
                enabled = comment.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(strings.submitReview)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
