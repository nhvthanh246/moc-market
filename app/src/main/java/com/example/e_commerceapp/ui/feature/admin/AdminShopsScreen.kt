package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults
import com.example.e_commerceapp.ui.components.Space

@Composable
fun AdminShopsScreen(
    shops: List<Shop>,
    products: List<Product>,
    onSetStatus: (String, ShopStatus) -> Unit
) {
    var filter by remember { mutableStateOf<ShopStatus?>(null) }
    var pendingShop by remember { mutableStateOf<Shop?>(null) }
    var pendingAction by remember { mutableStateOf<ShopAction?>(null) }
    val visibleShops = if (filter == null) shops else shops.filter { shop -> shop.status == filter }

    Column(Modifier.fillMaxSize().padding(horizontal = Space.page)) {
        AdminHeading("Gian hàng", "${shops.size} gian hàng toàn sàn")
        ShopFilterChips(shops, filter, onSelect = { status -> filter = status })
        if (visibleShops.isEmpty()) {
            AdminEmpty("Không có gian hàng", "Không có gian hàng nào ở trạng thái này.")
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Space.gap)) {
            items(visibleShops, key = { shop -> shop.id }) { shop ->
                val productCount = products.count { product -> product.shopId == shop.id }
                ShopRow(shop, productCount, onAction = { action ->
                    pendingShop = shop
                    pendingAction = action
                })
            }
        }
    }

    val shop = pendingShop
    val action = pendingAction
    if (shop != null && action != null) {
        ConfirmDialog(
            title = "${action.label} gian hàng?",
            message = "\"${shop.name}\" sẽ chuyển từ \"${shop.status.label}\" sang \"${action.target.label}\".",
            confirmText = action.label,
            destructive = action.target == ShopStatus.CLOSED,
            onConfirm = { onSetStatus(shop.id, action.target) },
            onDismiss = {
                pendingShop = null
                pendingAction = null
            }
        )
    }
}

@Composable
private fun ShopFilterChips(shops: List<Shop>, selected: ShopStatus?, onSelect: (ShopStatus?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = Space.gap),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Tất cả") }, modifier = Modifier.heightIn(min = 48.dp), colors = MarketComponentDefaults.filterChipColors())
        for (status in ShopStatus.entries) {
            val count = shops.count { shop -> shop.status == status }
            FilterChip(
                modifier = Modifier.heightIn(min = 48.dp),
                selected = selected == status,
                onClick = { onSelect(status) },
                label = { Text("${status.label} ($count)") },
                shape = MaterialTheme.shapes.small,
                colors = MarketComponentDefaults.filterChipColors()
            )
        }
    }
}

@Composable
private fun ShopRow(shop: Shop, productCount: Int, onAction: (ShopAction) -> Unit) {
    AdminPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AdminIcon(Icons.Outlined.Storefront)
            Text(shop.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        AdminBadge(shop.status.label, shopTone(shop.status))
        AdminSupporting("Chủ shop: ${shop.ownerEmail}")
        if (shop.description.isNotBlank()) AdminSupporting(shop.description)
        Text("$productCount sản phẩm", style = MaterialTheme.typography.labelLarge)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (action in shopActions(shop.status)) {
                AdminAction(action.label, when (action.target) {
                    ShopStatus.CLOSED -> AdminTone.ERROR
                    ShopStatus.SUSPENDED -> AdminTone.WARNING
                    else -> AdminTone.SUCCESS
                }) { onAction(action) }
            }
        }
    }
}
