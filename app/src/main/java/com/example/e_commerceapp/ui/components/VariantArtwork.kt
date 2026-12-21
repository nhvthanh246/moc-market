package com.example.e_commerceapp.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.SubcomposeAsyncImage
import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.model.Variant

private data class Illustration(
    val mockProductId: String,
    val mockVariantId: String,
    val mockSku: String,
    val backendSku: String,
    val standardFile: String,
    val standardRes: Int,
    val premiumRes: Int
)

private val illustrations = listOf(
    Illustration("1", "1-b", "SP1-CC", "P01-CC", "product_headphones.jpg", R.drawable.product_headphones, R.drawable.product_headphones_premium),
    Illustration("2", "2-b", "SP2-CC", "P02-CC", "product_tote_bag.jpg", R.drawable.product_tote_bag, R.drawable.product_tote_bag_premium),
    Illustration("3", "3-b", "SP3-CC", "P03-CC", "product_sneakers.jpg", R.drawable.product_sneakers, R.drawable.product_sneakers_premium),
    Illustration("4", "4-b", "SP4-CC", "P04-CC", "product_desk_lamp.jpg", R.drawable.product_desk_lamp, R.drawable.product_desk_lamp_premium),
    Illustration("5", "5-b", "SP5-CC", "P05-CC", "product_camera.jpg", R.drawable.product_camera, R.drawable.product_camera_premium),
    Illustration("6", "6-b", "SP6-CC", "P06-CC", "product_cream.jpg", R.drawable.product_cream, R.drawable.product_cream_premium),
    Illustration("7", "7-b", "SP7-CC", "P07-CC", "product_linen_shirt.jpg", R.drawable.product_linen_shirt, R.drawable.product_linen_shirt_premium),
    Illustration("8", "8-b", "SP8-CC", "P08-CC", "product_thermos.jpg", R.drawable.product_thermos, R.drawable.product_thermos_premium)
)

internal fun variantImageRes(product: Product, variant: Variant): Int? {
    if (product.variants.none { it.id == variant.id && it.sku == variant.sku }) return null
    val file = product.imageUrl?.substringBefore('?')?.substringBefore('#')?.substringAfterLast('/')
    return illustrations.firstOrNull { entry ->
        if (product.imageUrl == null) {
            product.id == entry.mockProductId &&
                variant.id == entry.mockVariantId &&
                variant.sku == entry.mockSku &&
                product.imageRes == entry.standardRes
        } else {
            variant.sku == entry.backendSku && file == entry.standardFile
        }
    }?.premiumRes
}

@Composable
internal fun VariantArtwork(product: Product, variant: Variant, modifier: Modifier = Modifier) {
    val image = variantImageRes(product, variant)
    Crossfade(
        targetState = image,
        modifier = modifier,
        animationSpec = tween(160),
        label = "Product variant artwork"
    ) { resource ->
        if (resource == null) {
            Artwork(product, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            SubcomposeAsyncImage(
                model = resource,
                contentDescription = product.name + ", " + variant.label,
                modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Fit,
                loading = { Artwork(product, contentScale = ContentScale.Fit) },
                error = { Artwork(product, contentScale = ContentScale.Fit) }
            )
        }
    }
}
