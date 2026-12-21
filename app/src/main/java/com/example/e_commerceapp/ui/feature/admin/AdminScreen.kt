package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.core.util.monthOf
import com.example.e_commerceapp.core.util.todayDisplay
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

data class AdminMenuItem(val title: String, val description: String, val route: String)

@Composable
fun AdminScreen(users: List<UserAccount>, shops: List<Shop>, products: List<Product>,
    orders: List<Order>, menu: List<AdminMenuItem>, onOpen: (String) -> Unit) {
    val thisMonth = monthOf(todayDisplay())
    val pending = shops.count { it.status == ShopStatus.PENDING }
    val icons = listOf(Icons.Outlined.People, Icons.Outlined.Storefront, Icons.Outlined.Category,
        Icons.Outlined.LocalOffer, Icons.Outlined.LocalShipping, Icons.Outlined.Analytics)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)) {
        AdminFeatured("MỘC MARKET · ADMIN", "Quản lý toàn sàn", "Tổng quan hoạt động hệ thống")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminPair(
                { StatCard("Tài khoản", users.size.toString(), it, Icons.Outlined.People) },
                { StatCard("Sản phẩm", products.size.toString(), it, Icons.Outlined.Inventory2) })
            AdminPair(
                { StatCard("Đơn hàng", orders.size.toString(), it, Icons.Outlined.ShoppingBag) },
                { StatCard("Doanh thu tháng $thisMonth", money(revenueInMonth(orders, thisMonth)), it, Icons.Outlined.AccountBalanceWallet) },
                wideValue = money(revenueInMonth(orders, thisMonth)).length > 10)
        }
        AdminPanel {
            Text("Tình trạng gian hàng · ${shops.size}", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().height(8.dp)) {
                if (shops.isEmpty()) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {}
                } else for (status in ShopStatus.entries) {
                    val count = shops.count { it.status == status }
                    if (count > 0) Surface(Modifier.weight(count.toFloat()).fillMaxHeight(),
                        color = adminToneColors(shopTone(status)).second) {}
                }
            }
            for (status in ShopStatus.entries) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { AdminBadge(status.label, shopTone(status)) }
                    Text(shops.count { it.status == status }.toString(), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        AdminPanel {
            Icon(Icons.Outlined.AssignmentLate, null, tint = MaterialTheme.colorScheme.primary)
            AdminBadge("Cần xử lý", if (pending > 0) AdminTone.WARNING else AdminTone.SUCCESS)
            Text("$pending gian hàng đang chờ duyệt", style = MaterialTheme.typography.titleMedium)
            AdminSupporting(if (pending > 0) "Xem mục Gian hàng để thực hiện các thao tác duyệt hiện có."
                else "Hiện không có gian hàng chờ duyệt.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Quản lý hệ thống", style = MaterialTheme.typography.titleMedium)
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
                menu.forEachIndexed { index, item ->
                    Surface(onClick = { onOpen(item.route) }, color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AdminIcon(icons.getOrElse(index) { Icons.Outlined.Settings })
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                AdminSupporting(item.description)
                            }
                            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (index < menu.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}
