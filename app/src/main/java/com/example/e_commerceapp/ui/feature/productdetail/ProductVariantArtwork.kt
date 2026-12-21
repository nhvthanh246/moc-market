package com.example.e_commerceapp.ui.feature.productdetail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.model.Variant
import com.example.e_commerceapp.ui.components.VariantArtwork
import com.example.e_commerceapp.ui.components.variantImageRes

internal fun variantIllustrationRes(product: Product, variant: Variant): Int? =
    variantImageRes(product, variant)

@Composable
internal fun ProductVariantArtwork(product: Product, variant: Variant, modifier: Modifier = Modifier) {
    VariantArtwork(product, variant, modifier)
}
