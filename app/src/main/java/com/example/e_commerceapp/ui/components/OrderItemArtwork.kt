package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.e_commerceapp.core.model.OrderItem
import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.model.Variant

internal fun orderItemVariant(item: OrderItem, product: Product?): Variant? =
    product?.takeIf { it.id == item.productId }?.variants?.firstOrNull { it.id == item.variantId }

@Composable
internal fun OrderItemArtwork(item: OrderItem, products: List<Product>, modifier: Modifier = Modifier) {
    val product = products.firstOrNull { it.id == item.productId }
    val variant = orderItemVariant(item, product)
    if (product != null && variant != null) {
        VariantArtwork(product, variant, modifier)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(
                Icons.Outlined.Inventory2,
                contentDescription = "Chưa có ảnh: " + item.name + ", " + item.variant,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
