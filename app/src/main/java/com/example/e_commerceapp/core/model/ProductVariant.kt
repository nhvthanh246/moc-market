package com.example.e_commerceapp.core.model

data class Variant(
    val id: String,
    val label: String,
    val price: Long,
    val stock: Int,
    val sku: String = "",
    val color: String = "",
    val size: String = "",
    val imageUrl: String? = null
)
