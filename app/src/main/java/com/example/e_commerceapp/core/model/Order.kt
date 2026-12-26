package com.example.e_commerceapp.core.model

data class OrderItem(
    val name: String,
    val variant: String,
    val unitPrice: Long,
    val quantity: Int,
    val productId: String,
    val variantId: String,
    val rating: Int? = null,
    val imageUrl: String? = null,
    val commissionRate: Double? = null
) {
    val lineTotal: Long
        get() = unitPrice * quantity
}

data class Order(
    val id: String,
    val shop: String,
    val date: String,
    val status: OrderStatus,
    val items: List<OrderItem>,
    val address: String,
    val shopId: String,
    val customerEmail: String = "",
    val shippingFee: Long = 0,
    val discount: Long = 0,
    val voucherCode: String? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.COD,
    val paymentStatus: PaymentStatus = PaymentStatus.PENDING,
    val shipment: Shipment? = null
) {
    val subtotal: Long
        get() = items.sumOf { item -> item.lineTotal }

    val total: Long
        get() = (subtotal + shippingFee - discount).coerceAtLeast(0)
}
