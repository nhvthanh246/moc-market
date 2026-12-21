package com.example.e_commerceapp.core.model

data class CartItem(
    val product: Product,
    val variant: Variant,
    val quantity: Int
)
