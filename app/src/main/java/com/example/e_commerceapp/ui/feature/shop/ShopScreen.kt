package com.example.e_commerceapp.ui.feature.shop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.feature.catalog.ProductStats
import com.example.e_commerceapp.ui.feature.catalog.productGrid

@Composable
fun ShopScreen(shop: Shop?, shopProducts: List<Product>, stats: Map<String, ProductStats>, open: (String) -> Unit) {
    if (shop == null || shop.status != ShopStatus.ACTIVE) {
        EmptyState("Gian hàng không khả dụng", "Gian hàng không tồn tại hoặc đang tạm ngưng.")
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 840.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.lg, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.lg)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(shop.name, style = MaterialTheme.typography.headlineMedium)
                    if (shop.description.isNotBlank()) {
                        Text(shop.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text("${shopProducts.size} sản phẩm đang bán", style = MaterialTheme.typography.titleLarge)
            }
            if (shopProducts.isEmpty()) {
                item { EmptyState("Chưa có sản phẩm", "Gian hàng chưa đăng sản phẩm nào.") }
            }
            productGrid(shopProducts, stats, open, columns)
        }
    }
}
