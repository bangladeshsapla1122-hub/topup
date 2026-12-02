package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.core.util.InvoiceAndReportExporter
import com.example.data.model.Coupon
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.ReportPeriod
import com.example.data.model.UiState
import com.example.ui.theme.DiscountCrimson
import com.example.ui.theme.ProsGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    language: AppLanguage,
    allOrdersState: UiState<List<Order>>,
    filteredOrders: List<Order>,
    selectedPeriod: ReportPeriod,
    productsState: UiState<List<Product>>,
    couponsState: UiState<List<Coupon>>,
    customerCount: Int,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onUpdateOrderStatus: (Order, OrderStatus, PaymentStatus) -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSaveCoupon: (Coupon) -> Unit,
    onDeleteCoupon: (String) -> Unit,
    onPublishBroadcast: (String, String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        strings.adminTabAnalytics,
        strings.adminTabOrders,
        strings.adminTabCatalog,
        strings.adminTabMarketing
    )

    val allOrders = (allOrdersState as? UiState.Success)?.data.orEmpty()
    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val allCoupons = (couponsState as? UiState.Success)?.data.orEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        when (selectedTab) {
            0 -> AdminAnalyticsTab(allOrders, allProducts, customerCount, language)
            1 -> AdminOrdersReportsTab(
                filteredOrders = filteredOrders,
                selectedPeriod = selectedPeriod,
                onSelectPeriod = onSelectPeriod,
                onUpdateOrderStatus = onUpdateOrderStatus
            )
            2 -> AdminCatalogTab(
                products = allProducts,
                language = language,
                onSeedCatalog = onSeedCatalog,
                onSaveProduct = onSaveProduct,
                onDeleteProduct = onDeleteProduct
            )
            3 -> AdminMarketingTab(
                coupons = allCoupons,
                onSaveCoupon = onSaveCoupon,
                onDeleteCoupon = onDeleteCoupon,
                onPublishBroadcast = onPublishBroadcast
            )
        }
    }
}

@Composable
private fun AdminAnalyticsTab(
    orders: List<Order>,
    products: List<Product>,
    customerCount: Int,
    language: AppLanguage
) {
    val strings = LocalStrings.current
    val validOrders = orders.filter { it.status != OrderStatus.CANCELLED.name }
    val totalRevenue = validOrders.sumOf { it.totalBdt }
    val pendingCount = orders.count { it.status == OrderStatus.PENDING.name }
    val topProducts = products.sortedByDescending { it.soldCount }.take(5)
    val recentRevs = validOrders.take(7).reversed().map { it.totalBdt.toFloat() }
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(strings.totalRevenue, "${strings.currencySymbol}$totalRevenue", Modifier.weight(1f))
                MetricTile(strings.totalOrdersCount, "${orders.size}", Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(strings.pendingOrdersCount, "$pendingCount", Modifier.weight(1f))
                MetricTile(strings.totalCustomers, "$customerCount", Modifier.weight(1f))
            }
        }

        // Revenue Bar Chart Canvas
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(strings.revenueTrend, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    if (recentRevs.isEmpty()) {
                        Text("No order revenue data yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                            val maxVal = (recentRevs.maxOrNull() ?: 1f).coerceAtLeast(1f)
                            val count = recentRevs.size
                            val slotWidth = size.width / count
                            val barWidth = slotWidth * 0.56f
                            recentRevs.forEachIndexed { idx, value ->
                                val barHeight = (value / maxVal) * (size.height - 16f)
                                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.topSellingProducts, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    topProducts.forEachIndexed { idx, p ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${idx + 1}. ${p.localizedTitle(language)}", modifier = Modifier.weight(1f))
                            Text("${p.soldCount} sold", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AdminOrdersReportsTab(
    filteredOrders: List<Order>,
    selectedPeriod: ReportPeriod,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onUpdateOrderStatus: (Order, OrderStatus, PaymentStatus) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var searchSerial by remember { mutableStateOf("") }

    val visibleOrders = remember(filteredOrders, searchSerial) {
        val q = searchSerial.trim().lowercase()
        if (q.isEmpty()) filteredOrders
        else filteredOrders.filter {
            it.serialNumber.lowercase().contains(q) ||
                it.customerName.lowercase().contains(q) ||
                it.customerPhone.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportPeriod.entries.forEach { period ->
                    val label = when (period) {
                        ReportPeriod.DAILY -> strings.filterDaily
                        ReportPeriod.WEEKLY -> strings.filterWeekly
                        ReportPeriod.MONTHLY -> strings.filterMonthly
                        ReportPeriod.YEARLY -> strings.filterYearly
                        ReportPeriod.LIFETIME -> strings.filterLifetime
                    }
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        label = { Text(label) }
                    )
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { InvoiceAndReportExporter.exportAdminOrdersPdf(context, visibleOrders, selectedPeriod) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportPdfReport)
                }
                OutlinedButton(
                    onClick = { InvoiceAndReportExporter.exportAdminOrdersCsv(context, visibleOrders, selectedPeriod) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportCsvReport)
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchSerial,
                onValueChange = { searchSerial = it },
                placeholder = { Text("Search #0001, name, phone...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(visibleOrders, key = { it.id }) { order ->
            AdminOrderManageCard(order = order, onUpdateOrderStatus = onUpdateOrderStatus)
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun AdminOrderManageCard(
    order: Order,
    onUpdateOrderStatus: (Order, OrderStatus, PaymentStatus) -> Unit
) {
    var statusMenuOpen by remember { mutableStateOf(false) }
    var payMenuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${order.serialNumber} • ${order.customerName}", fontWeight = FontWeight.Bold)
                Text("৳${order.totalBdt}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Text("${order.customerPhone} • ${order.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Pay: ${order.paymentMethod} (${order.paymentStatus})" +
                    if (!order.transactionId.isNullOrBlank()) " • TxID: ${order.transactionId}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    OutlinedButton(onClick = { statusMenuOpen = true }, shape = RoundedCornerShape(10.dp)) {
                        Text("Status: ${order.status}", style = MaterialTheme.typography.labelSmall)
                    }
                    DropdownMenu(expanded = statusMenuOpen, onDismissRequest = { statusMenuOpen = false }) {
                        OrderStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.name) },
                                onClick = {
                                    statusMenuOpen = false
                                    onUpdateOrderStatus(order, st, order.parsedPaymentStatus)
                                }
                            )
                        }
                    }
                }
                Column {
                    OutlinedButton(onClick = { payMenuOpen = true }, shape = RoundedCornerShape(10.dp)) {
                        Text("Pay: ${order.paymentStatus}", style = MaterialTheme.typography.labelSmall)
                    }
                    DropdownMenu(expanded = payMenuOpen, onDismissRequest = { payMenuOpen = false }) {
                        PaymentStatus.entries.forEach { ps ->
                            DropdownMenuItem(
                                text = { Text(ps.name) },
                                onClick = {
                                    payMenuOpen = false
                                    onUpdateOrderStatus(order, order.parsedStatus, ps)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCatalogTab(
    products: List<Product>,
    language: AppLanguage,
    onSeedCatalog: () -> Unit,
    onSaveProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    val strings = LocalStrings.current
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog || editingProduct != null) {
        AdminProductDialog(
            initialProduct = editingProduct,
            onDismiss = {
                showCreateDialog = false
                editingProduct = null
            },
            onSave = { prod ->
                onSaveProduct(prod)
                showCreateDialog = false
                editingProduct = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addProduct)
                }
                if (products.isEmpty()) {
                    OutlinedButton(onClick = onSeedCatalog, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.seedCatalogBtn)
                    }
                }
            }
        }
        items(products, key = { it.id }) { prod ->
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.localizedTitle(language), fontWeight = FontWeight.Bold)
                        Text(
                            "${prod.category} • ৳${prod.discountedPriceBdt} (-${prod.discountPercent}%) • Stock: ${prod.stockCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingProduct = prod }) {
                        Icon(Icons.Default.Edit, contentDescription = strings.editProduct)
                    }
                    IconButton(onClick = { onDeleteProduct(prod.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = DiscountCrimson)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun AdminMarketingTab(
    coupons: List<Coupon>,
    onSaveCoupon: (Coupon) -> Unit,
    onDeleteCoupon: (String) -> Unit,
    onPublishBroadcast: (String, String, String, String, String) -> Unit
) {
    val strings = LocalStrings.current
    var code by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("15") }
    var minOrderText by remember { mutableStateOf("500") }
    var isPercent by remember { mutableStateOf(true) }

    var bTitleEn by remember { mutableStateOf("") }
    var bTitleBn by remember { mutableStateOf("") }
    var bBodyEn by remember { mutableStateOf("") }
    var bBodyBn by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.createCouponBtn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase() },
                        label = { Text("Code (e.g. EID25)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = valueText,
                            onValueChange = { valueText = it.filter(Char::isDigit) },
                            label = { Text(if (isPercent) "% Off" else "৳ Off") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minOrderText,
                            onValueChange = { minOrderText = it.filter(Char::isDigit) },
                            label = { Text("Min Order ৳") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Percentage Discount?")
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = isPercent, onCheckedChange = { isPercent = it })
                    }
                    Button(
                        onClick = {
                            val v = valueText.toLongOrNull() ?: 10L
                            val min = minOrderText.toLongOrNull() ?: 0L
                            onSaveCoupon(
                                Coupon(
                                    code = code,
                                    discountType = if (isPercent) "PERCENT" else "FIXED",
                                    discountValue = v,
                                    minOrderBdt = min,
                                    active = true,
                                    descriptionEn = if (isPercent) "$v% OFF min ৳$min" else "৳$v OFF min ৳$min",
                                    descriptionBn = if (isPercent) "৳$min+ অর্ডারে $v% ছাড়" else "৳$min+ অর্ডারে ৳$v ছাড়"
                                )
                            )
                            code = ""
                        },
                        enabled = code.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.createCouponBtn)
                    }
                }
            }
        }

        items(coupons, key = { it.code }) { coupon ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(coupon.code, fontWeight = FontWeight.Bold, color = ProsGreen)
                        Text(coupon.descriptionEn, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = coupon.active,
                        onCheckedChange = { onSaveCoupon(coupon.copy(active = it)) }
                    )
                    IconButton(onClick = { onDeleteCoupon(coupon.code) }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = DiscountCrimson)
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.sendBroadcastBtn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = bTitleEn, onValueChange = { bTitleEn = it }, label = { Text("Headline (EN)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bTitleBn, onValueChange = { bTitleBn = it }, label = { Text("শিরোনাম (বাংলা)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bBodyEn, onValueChange = { bBodyEn = it }, label = { Text("Message (EN)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bBodyBn, onValueChange = { bBodyBn = it }, label = { Text("বার্তা (বাংলা)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onPublishBroadcast(bTitleEn, bTitleBn, bBodyEn, bBodyBn, "FLASH_SALE")
                            bTitleEn = ""; bTitleBn = ""; bBodyEn = ""; bBodyBn = ""
                        },
                        enabled = bTitleEn.isNotBlank() && bBodyEn.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.sendBroadcastBtn)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
