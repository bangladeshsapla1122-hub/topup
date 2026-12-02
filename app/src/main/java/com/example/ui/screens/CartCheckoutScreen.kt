package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.core.util.InvoiceAndReportExporter
import com.example.core.util.WhatsAppHelper
import com.example.data.model.Coupon
import com.example.data.model.DeliveryZone
import com.example.data.model.Order
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.UserProfile
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.ProductImageView
import com.example.ui.components.QuantityStepper
import com.example.ui.theme.BkashPink
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.ProsGreen
import com.example.ui.theme.RocketPurple
import com.example.ui.theme.UpayBlue
import com.example.ui.theme.WhatsAppGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartCheckoutScreen(
    language: AppLanguage,
    cartLines: List<Pair<Product, Long>>,
    appliedCoupon: Coupon?,
    userProfile: UserProfile?,
    onToggleLanguage: () -> Unit,
    onBack: () -> Unit,
    onUpdateCartQty: (String, Long) -> Unit,
    onApplyCoupon: (String) -> Boolean,
    onRemoveCoupon: () -> Unit,
    onPlaceOrder: suspend (
        name: String,
        phone: String,
        address: String,
        zone: DeliveryZone,
        paymentMethod: PaymentMethod,
        instantGatewayPaid: Boolean,
        transactionId: String?
    ) -> Result<Order>,
    onOrderCompletedNavigateOrders: () -> Unit
) {
    BackHandler { onBack() }

    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var promoInput by remember { mutableStateOf("") }
    var promoFeedback by remember { mutableStateOf<String?>(null) }

    var customerName by remember { mutableStateOf(userProfile?.displayName ?: "") }
    var customerPhone by remember { mutableStateOf(userProfile?.phone ?: "") }
    var deliveryAddress by remember { mutableStateOf(userProfile?.defaultAddress ?: "") }
    var deliveryZone by remember { mutableStateOf(DeliveryZone.INSIDE_DHAKA) }

    var paymentMethod by remember { mutableStateOf(PaymentMethod.COD) }
    var instantGatewayMode by remember { mutableStateOf(false) }
    var transactionId by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var confirmedOrder by remember { mutableStateOf<Order?>(null) }

    LaunchedEffect(userProfile) {
        if (customerName.isBlank() && !userProfile?.displayName.isNullOrBlank()) {
            customerName = userProfile?.displayName ?: ""
        }
        if (customerPhone.isBlank() && !userProfile?.phone.isNullOrBlank()) {
            customerPhone = userProfile?.phone ?: ""
        }
        if (deliveryAddress.isBlank() && !userProfile?.defaultAddress.isNullOrBlank()) {
            deliveryAddress = userProfile?.defaultAddress ?: ""
        }
    }

    val subtotal = cartLines.sumOf { (p, q) -> p.discountedPriceBdt * q }
    val discount = appliedCoupon?.computeDiscount(subtotal) ?: 0L
    val deliveryFee = if (cartLines.isEmpty()) 0L else deliveryZone.feeBdt
    val grandTotal = (subtotal - discount + deliveryFee).coerceAtLeast(0L)

    if (confirmedOrder != null) {
        val order = confirmedOrder!!
        AlertDialog(
            onDismissRequest = {},
            icon = {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ProsGreen, modifier = Modifier.size(44.dp))
            },
            title = { Text(strings.orderSuccessTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.orderSuccessSubtitle)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = order.serialNumber,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    Text("${strings.grandTotalLabel}: ${strings.currencySymbol}${order.totalBdt} (${order.paymentMethod})")
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            InvoiceAndReportExporter.generateAndShareOrderInvoicePdf(context, order, language)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.downloadInvoicePdf)
                    }
                    Button(
                        onClick = { WhatsAppHelper.openOrderSupport(context, order, language) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shareOnWhatsapp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    confirmedOrder = null
                    onOrderCompletedNavigateOrders()
                }) {
                    Text(strings.ordersTitle)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmedOrder = null
                    onBack()
                }) {
                    Text(strings.continueShopping)
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.cartTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                }
            )
        }
    ) { innerPadding ->
        if (cartLines.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.ShoppingBag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(strings.emptyCartTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(strings.emptyCartSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                Button(onClick = onBack, shape = RoundedCornerShape(14.dp)) {
                    Text(strings.continueShopping)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Cart items
                cartLines.forEach { (product, qty) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductImageView(
                                frameSpec = product.imageFrames.firstOrNull() ?: "",
                                contentDescription = product.localizedTitle(language),
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.localizedTitle(language),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2
                                )
                                Text(
                                    text = "${strings.currencySymbol}${product.discountedPriceBdt} × $qty = ${strings.currencySymbol}${product.discountedPriceBdt * qty}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            QuantityStepper(
                                quantity = qty.toInt(),
                                onDecrease = { onUpdateCartQty(product.id, qty - 1L) },
                                onIncrease = { onUpdateCartQty(product.id, qty + 1L) },
                                compact = true
                            )
                            IconButton(onClick = { onUpdateCartQty(product.id, 0L) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Promo Code
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = promoInput,
                                onValueChange = { promoInput = it },
                                placeholder = { Text(strings.promoCodeHint) },
                                leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            if (appliedCoupon == null) {
                                Button(
                                    onClick = {
                                        val ok = onApplyCoupon(promoInput)
                                        promoFeedback = if (ok) strings.promoAppliedMsg else strings.promoInvalidMsg
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Text(strings.applyPromo)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        onRemoveCoupon()
                                        promoFeedback = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Text(strings.removePromo)
                                }
                            }
                        }
                        if (promoFeedback != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = promoFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (appliedCoupon != null) ProsGreen else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Delivery Zone Calculator
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(strings.deliveryZoneTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = deliveryZone == DeliveryZone.INSIDE_DHAKA,
                                onClick = { deliveryZone = DeliveryZone.INSIDE_DHAKA },
                                label = { Text(strings.insideDhaka) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = deliveryZone == DeliveryZone.OUTSIDE_DHAKA,
                                onClick = { deliveryZone = DeliveryZone.OUTSIDE_DHAKA },
                                label = { Text(strings.outsideDhaka) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Customer Details
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.customerDetailsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            label = { Text(strings.fullNameLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text(strings.phoneLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
                        )
                        OutlinedTextField(
                            value = deliveryAddress,
                            onValueChange = { deliveryAddress = it },
                            label = { Text(strings.addressLabel) },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                        )
                    }
                }

                // Payment Methods (COD + bKash, Nagad, Rocket, Upay)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.paymentMethodTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val options = listOf(
                            Triple(PaymentMethod.COD, strings.payCod, MaterialTheme.colorScheme.primary),
                            Triple(PaymentMethod.BKASH, strings.payBkash, BkashPink),
                            Triple(PaymentMethod.NAGAD, strings.payNagad, NagadOrange),
                            Triple(PaymentMethod.ROCKET, strings.payRocket, RocketPurple),
                            Triple(PaymentMethod.UPAY, strings.payUpay, UpayBlue)
                        )
                        options.forEach { (method, label, accent) ->
                            val selected = paymentMethod == method
                            Surface(
                                onClick = { paymentMethod = method },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outline),
                                color = if (selected) accent.copy(alpha = 0.08f) else Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected, onClick = { paymentMethod = method })
                                    Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = accent)
                                }
                            }
                        }

                        if (paymentMethod != PaymentMethod.COD) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.paymentNumberInfo, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = !instantGatewayMode,
                                            onClick = { instantGatewayMode = false },
                                            label = { Text(strings.paymentModeManual, style = MaterialTheme.typography.labelSmall) }
                                        )
                                        FilterChip(
                                            selected = instantGatewayMode,
                                            onClick = { instantGatewayMode = true },
                                            label = { Text(strings.paymentModeAuto, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    if (!instantGatewayMode) {
                                        OutlinedTextField(
                                            value = transactionId,
                                            onValueChange = { transactionId = it },
                                            placeholder = { Text(strings.transactionIdHint) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Summary & Confirm
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryRow(strings.subtotalLabel, "${strings.currencySymbol}$subtotal")
                        SummaryRow(strings.deliveryChargeLabel, "${strings.currencySymbol}$deliveryFee")
                        if (discount > 0L) {
                            SummaryRow(strings.discountLabel, "-${strings.currencySymbol}$discount", ProsGreen)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.grandTotalLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${strings.currencySymbol}$grandTotal",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (submitError != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(submitError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (customerName.trim().length < 2 || customerPhone.trim().length < 6 || deliveryAddress.trim().length < 5) {
                                    submitError = if (language == AppLanguage.BN) {
                                        "দয়া করে নাম, সঠিক ফোন নম্বর এবং পূর্ণ ঠিকানা দিন।"
                                    } else {
                                        "Please enter valid Name, Phone Number, and Delivery Address."
                                    }
                                    return@Button
                                }
                                if (paymentMethod != PaymentMethod.COD && !instantGatewayMode && transactionId.trim().length < 4) {
                                    submitError = if (language == AppLanguage.BN) {
                                        "অনুগ্রহ করে ট্রানজেকশন আইডি (TxID) লিখুন অথবা ইনস্ট্যান্ট গেটওয়ে বেছে নিন।"
                                    } else {
                                        "Enter your Transaction ID (TxID) or select Instant Gateway."
                                    }
                                    return@Button
                                }
                                isSubmitting = true
                                submitError = null
                                scope.launch {
                                    val tx = if (paymentMethod != PaymentMethod.COD && instantGatewayMode) {
                                        "GW-${System.currentTimeMillis().toString().takeLast(8)}"
                                    } else {
                                        transactionId.trim().ifBlank { null }
                                    }
                                    val res = onPlaceOrder(
                                        customerName,
                                        customerPhone,
                                        deliveryAddress,
                                        deliveryZone,
                                        paymentMethod,
                                        instantGatewayMode,
                                        tx
                                    )
                                    isSubmitting = false
                                    res.onSuccess { confirmedOrder = it }
                                        .onFailure { submitError = it.localizedMessage ?: "Failed to place order" }
                                }
                            },
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("confirm_order_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text(strings.confirmOrderBtn, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
