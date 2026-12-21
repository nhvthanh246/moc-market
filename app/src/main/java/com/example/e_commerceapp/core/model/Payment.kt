package com.example.e_commerceapp.core.model

enum class PaymentMethod(val label: String) {
    COD("Thanh toán khi nhận hàng"),
    BANK_TRANSFER("Chuyển khoản"),
    E_WALLET("Ví điện tử"),
    CARD("Thẻ")
}

enum class PaymentStatus(val label: String) {
    PENDING("Chờ thanh toán"),
    SUCCEEDED("Đã thanh toán"),
    FAILED("Thất bại"),
    REFUNDED("Đã hoàn tiền")
}
