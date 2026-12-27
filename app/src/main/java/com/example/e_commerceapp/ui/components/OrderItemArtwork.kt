package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.OrderItem
import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.model.Variant

internal fun orderItemVariant(item: OrderItem, product: Product?): Variant? =
    product?.takeIf { it.id == item.productId }?.variants?.firstOrNull { it.id == item.variantId }

@Composable
internal fun OrderItemArtwork(item: OrderItem, products: List<Product>, modifier: Modifier = Modifier) {
    val product = products.firstOrNull { it.id == item.productId }
    val variant = orderItemVariant(item, product)
    val imageUrl = item.imageUrl
    if (product != null && variant != null) {
        VariantArtwork(product, variant, modifier)
    } else if (imageUrl != null) {
        val bundled = bundledImageFor(imageUrl)
        if (bundled != null) {
            Image(
                painter = painterResource(bundled),
                contentDescription = item.name + ", " + item.variant,
                contentScale = ContentScale.Fit,
                modifier = modifier
            )
        } else {
            AsyncImage(
                model = imageUrl,
                contentDescription = item.name + ", " + item.variant,
                contentScale = ContentScale.Fit,
                placeholder = painterResource(R.drawable.app_logo),
                error = painterResource(R.drawable.app_logo),
                modifier = modifier
            )
        }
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
