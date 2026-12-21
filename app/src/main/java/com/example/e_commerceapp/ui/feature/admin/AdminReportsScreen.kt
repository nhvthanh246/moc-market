package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money

@Composable
fun AdminReportsScreen(orders: List<Order>, shops: List<Shop>, products: List<Product>, categories: List<Category>) {
    val overall = overallCancelRate(orders)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)) {
        AdminHeading("Báo cáo", "Tổng quan hiệu quả hoạt động toàn sàn")
        AdminFeatured("Tổng doanh thu", money(totalRevenue(orders)),
            "Doanh thu = tiền hàng của các đơn Hoàn thành (không gồm phí ship).")
        AdminPair(
            { StatCard("Hoa hồng sàn", money(totalCommission(orders, products, categories)), it, Icons.Outlined.AccountBalanceWallet) },
            { StatCard("Tỉ lệ hủy toàn sàn", "${percentText(overall.rate)} (${overall.cancelled}/${overall.total} đơn)", it, Icons.Outlined.Cancel) },
            wideValue = true
        )
        AdminMonthlyChart(revenueByMonth(orders))
        AdminAmountChart("Top 5 gian hàng", topShops(orders, shops), ranked = true)
        TopProductsCard(topProducts(orders))
        AdminAmountChart("Doanh thu theo gian hàng", revenueByShop(orders, shops))
        AdminAmountChart("Doanh thu theo danh mục", revenueByCategory(orders, products, categories))
        AdminAmountChart("Hoa hồng theo gian hàng", commissionByShop(orders, shops, products, categories))
        CancelRateCard(cancelRateByShop(orders, shops))
    }
}

@Composable
private fun TopProductsCard(products: List<ProductSales>) {
    AdminPanel {
        Text("Top 5 sản phẩm", style = MaterialTheme.typography.titleMedium)
        if (products.isEmpty()) AdminSupporting("Chưa có dữ liệu")
        products.forEachIndexed { index, product ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AdminBadge("Hạng ${index + 1}", AdminTone.SUCCESS)
            Text(product.name, style = MaterialTheme.typography.titleMedium)
            AdminSupporting("Đã bán ${product.quantity} sản phẩm")
            Text(money(product.revenue), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun CancelRateCard(rows: List<CancelRateRow>) {
    AdminPanel {
        Text("Tỉ lệ hủy theo gian hàng", style = MaterialTheme.typography.titleMedium)
        if (rows.isEmpty()) AdminSupporting("Chưa có dữ liệu")
        for (row in rows) LabelValueRow(row.label, "${percentText(row.rate)} (${row.cancelled}/${row.total})")
    }
}
