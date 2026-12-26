package com.example.e_commerceapp.core.model

enum class OrderStatus(val label: String) {
    PENDING("Chờ xác nhận"),
    CONFIRMED("Đã xác nhận"),
    SHIPPING("Đang giao"),
    DELIVERED("Đã giao"),
    COMPLETED("Hoàn thành"),
    CANCELLED("Đã hủy"),
    FAILED("Giao thất bại");

    val canCancel: Boolean
        get() = this == PENDING || this == CONFIRMED
}
