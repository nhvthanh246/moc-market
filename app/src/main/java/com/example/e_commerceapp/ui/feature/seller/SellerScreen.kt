package com.example.e_commerceapp.ui.feature.seller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

enum class SellerSection(val label: String) {
    PRODUCTS("Sản phẩm"),
    ADD_PRODUCT("Thêm sản phẩm"),
    ORDERS("Đơn hàng"),
    VOUCHERS("Voucher của shop"),
    STATS("Thống kê"),
    EDIT_SHOP("Sửa thông tin shop")
}

@Composable
fun SellerScreen(
    shop: Shop?,
    products: List<Product>,
    stockUsed: Map<String, Int>,
    orders: List<Order>,
    vouchers: List<Voucher>,
    onRegisterShop: (String, String) -> Unit,
    onOpen: (SellerSection) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (shop == null) {
            RegisterShopForm(onRegisterShop)
        } else if (shop.status != ShopStatus.ACTIVE) {
            Text("Gian hàng ${shop.name}", style = MaterialTheme.typography.headlineMedium)
            ShopNotActiveCard(shop)
        } else {
            SellerDashboard(shop, products, stockUsed, orders, vouchers, onOpen)
        }
    }
}

@Composable
private fun RegisterShopForm(onRegisterShop: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    Text("Đăng ký mở gian hàng", style = MaterialTheme.typography.headlineMedium)
    Text("Tài khoản này chưa có gian hàng. Gửi đăng ký để Admin duyệt, sau đó bạn có thể bắt đầu bán.")
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Tên gian hàng") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = description,
        onValueChange = { description = it },
        label = { Text("Mô tả") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth()
    )
    Button(onClick = { onRegisterShop(name, description) }, modifier = Modifier.fillMaxWidth()) {
        Text("Gửi đăng ký")
    }
}

@Composable
fun ShopNotActiveCard(shop: Shop) {
    val message = if (shop.status == ShopStatus.PENDING) {
        "Gian hàng đang chờ Admin duyệt. Bạn sẽ quản lý sản phẩm và đơn hàng sau khi được duyệt."
    } else if (shop.status == ShopStatus.SUSPENDED) {
        "Gian hàng đang bị tạm ngưng. Vui lòng liên hệ Admin để được mở lại."
    } else {
        "Gian hàng đã đóng. Không thể bán hàng."
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.fillMaxWidth().padding(Space.md), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Trạng thái: ${shop.status.label}", style = MaterialTheme.typography.titleMedium)
            Text(message)
        }
    }
}

@Composable
fun SellerBlockedScreen(shop: Shop?, message: String = "Tài khoản này chưa có gian hàng.") {
    Column(Modifier.fillMaxSize().padding(Space.page), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (shop == null) {
            Text(message)
        } else {
            ShopNotActiveCard(shop)
        }
    }
}

@Composable
private fun SellerDashboard(
    shop: Shop,
    products: List<Product>,
    stockUsed: Map<String, Int>,
    orders: List<Order>,
    vouchers: List<Voucher>,
    onOpen: (SellerSection) -> Unit
) {
    val pendingCount = orders.count { order -> order.status == OrderStatus.PENDING }
    val toShipCount = orders.count { order -> order.status == OrderStatus.CONFIRMED }
    val sellingCount = products.count { product -> product.status == ProductStatus.ACTIVE }
    val lowStockCount = lowStockItems(products, stockUsed).size
    val activeVoucherCount = vouchers.count { voucher -> voucher.active }

    Text("Gian hàng ${shop.name}", style = MaterialTheme.typography.headlineMedium)
    Text(shop.status.label, color = MaterialTheme.colorScheme.primary)
    if (shop.description.isNotBlank()) {
        Text(shop.description, style = MaterialTheme.typography.bodyMedium)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
        CountCard("Đang bán", "$sellingCount/${products.size}", Modifier.weight(1f))
        CountCard("Chờ xác nhận", "$pendingCount", Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
        CountCard("Chờ giao", "$toShipCount", Modifier.weight(1f))
        CountCard("Sắp hết hàng", "$lowStockCount", Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
        CountCard("Voucher đang chạy", "$activeVoucherCount", Modifier.weight(1f))
        CountCard("Doanh thu", money(totalRevenue(orders)), Modifier.weight(1f))
    }

    Text("Quản lý", style = MaterialTheme.typography.titleMedium)
    for (section in SellerSection.entries) {
        OutlinedButton(onClick = { onOpen(section) }, modifier = Modifier.fillMaxWidth()) {
            Text(section.label)
        }
    }
}

@Composable
private fun CountCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(Space.sm)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
fun EditShopScreen(shop: Shop, onSave: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(shop.name) }
    var description by rememberSaveable { mutableStateOf(shop.description) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Sửa thông tin shop", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Tên gian hàng") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Mô tả") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { onSave(name, description) }, modifier = Modifier.fillMaxWidth()) {
            Text("Lưu")
        }
    }
}
