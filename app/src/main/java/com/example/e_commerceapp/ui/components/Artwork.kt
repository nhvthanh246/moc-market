package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.Product

private val bundledImages = mapOf(
    "product_headphones.jpg" to R.drawable.product_headphones,
    "product_tote_bag.jpg" to R.drawable.product_tote_bag,
    "product_sneakers.jpg" to R.drawable.product_sneakers,
    "product_desk_lamp.jpg" to R.drawable.product_desk_lamp,
    "product_camera.jpg" to R.drawable.product_camera,
    "product_cream.jpg" to R.drawable.product_cream,
    "product_linen_shirt.jpg" to R.drawable.product_linen_shirt,
    "product_thermos.jpg" to R.drawable.product_thermos
)

fun bundledImageFor(imageUrl: String?): Int? = imageUrl?.substringAfterLast('/')?.let(bundledImages::get)

@Composable
fun Artwork(product: Product, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val imageModifier = modifier.clip(MaterialTheme.shapes.medium)
    val bundled = bundledImageFor(product.imageUrl)
    when {
        bundled != null -> Image(
            painter = painterResource(bundled),
            contentDescription = product.name,
            contentScale = contentScale,
            modifier = imageModifier
        )
        product.imageUrl != null -> AsyncImage(
            model = product.imageUrl,
            contentDescription = product.name,
            contentScale = contentScale,
            placeholder = painterResource(R.drawable.app_logo),
            error = painterResource(R.drawable.app_logo),
            modifier = imageModifier
        )
        else -> Image(
            painter = painterResource(product.imageRes),
            contentDescription = product.name,
            contentScale = contentScale,
            modifier = imageModifier
        )
    }
}
