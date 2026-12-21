package com.example.e_commerceapp.core.model

enum class ShopStatus(val label: String) {
    PENDING("Chờ duyệt"),
    ACTIVE("Đang hoạt động"),
    SUSPENDED("Tạm ngưng"),
    CLOSED("Đã đóng")
}

data class Shop(
    val id: String,
    val name: String,
    val ownerEmail: String = "",
    val description: String = "",
    val status: ShopStatus = ShopStatus.ACTIVE
)
