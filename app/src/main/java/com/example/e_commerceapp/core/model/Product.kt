package com.example.e_commerceapp.core.model

enum class ProductStatus(val label: String) {
    ACTIVE("Đang bán"),
    HIDDEN("Đã ẩn"),
    DISCONTINUED("Ngừng bán")
}

data class Product(
    val id: String,
    val name: String,
    val category: String,
    val shop: String,
    val imageRes: Int,
    val description: String,
    val rating: String,
    val variants: List<Variant>,
    val categoryId: String,
    val shopId: String,
    val status: ProductStatus = ProductStatus.ACTIVE,
    val imageUrl: String? = null
)
