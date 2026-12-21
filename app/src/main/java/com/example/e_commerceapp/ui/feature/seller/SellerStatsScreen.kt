package com.example.e_commerceapp.ui.feature.seller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun SellerStatsScreen(
    orders: List<Order>,
    products: List<Product>,
    stockUsed: Map<String, Int>,
    categories: List<Category>
) {
    val revenue = totalRevenue(orders)
    val fee = commission(orders, products, categories)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.gap)
    ) {
        Text("Thống kê", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Doanh thu chỉ tính đơn Hoàn thành: tiền hàng, không trừ voucher, không gồm phí vận chuyển.",
            style = MaterialTheme.typography.bodySmall
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 600.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.gap)) {
                    StatCard("Doanh thu", money(revenue), Modifier.fillMaxWidth())
                    StatCard("Tỉ lệ hủy", percentText(cancelRate(orders)), Modifier.fillMaxWidth())
                    StatCard("Hoa hồng sàn", money(fee), Modifier.fillMaxWidth())
                    StatCard("Thực nhận", money(revenue - fee), Modifier.fillMaxWidth())
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Space.gap)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
                        StatCard("Doanh thu", money(revenue), Modifier.weight(1f))
                        StatCard("Tỉ lệ hủy", percentText(cancelRate(orders)), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
                        StatCard("Hoa hồng sàn", money(fee), Modifier.weight(1f))
                        StatCard("Thực nhận", money(revenue - fee), Modifier.weight(1f))
                    }
                }
            }
        }

        RevenueSection("Doanh thu theo ngày", revenueByDay(orders))
        RevenueSection("Doanh thu theo tháng", revenueByMonth(orders))

        SectionTitle("Sản phẩm bán chạy")
        val best = bestSellers(orders)
        if (best.isEmpty()) {
            Text("Chưa có sản phẩm nào được bán.")
        }
        for ((index, item) in best.withIndex()) {
            StatLine("${index + 1}. ${item.name}", "${item.quantity} sp • ${money(item.revenue)}")
        }

        SectionTitle("Sắp hết hàng (còn ≤ $LOW_STOCK_THRESHOLD)")
        val lowStock = lowStockItems(products, stockUsed)
        if (lowStock.isEmpty()) {
            Text("Tất cả biến thể còn đủ hàng.")
        }
        for (item in lowStock) {
            StatLine("${item.productName} (${item.variantLabel})", "Còn ${item.available}", isWarning = true)
        }
    }
}

@Composable
private fun RevenueSection(title: String, rows: List<RevenueRow>) {
    SectionTitle(title)
    if (rows.isEmpty()) {
        Text("Chưa có đơn hoàn thành.")
    }
    for (row in rows) {
        StatLine(row.label, "${money(row.revenue)} • ${row.orderCount} đơn")
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(Space.sm)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StatLine(title: String, value: String, isWarning: Boolean = false) {
    val color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 400.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(title, color = color)
                Text(value, color = color)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(title, modifier = Modifier.weight(1f), color = color)
                Text(value, color = color)
            }
        }
    }
}
