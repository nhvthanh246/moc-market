package com.example.e_commerceapp.data.remote.order

import kotlinx.serialization.Serializable

@Serializable
data class OrderDto(
    val id: Long,
    val customerEmail: String? = null,
    val customerName: String? = null,
    val shopId: Long,
    val shopName: String = "",
    val status: String,
    val recipientName: String = "",
    val recipientPhone: String = "",
    val shippingAddress: String = "",
    val shippingFee: Long = 0,
    val discountAmount: Long = 0,
    val voucherCode: String? = null,
    val cancelReason: String? = null,
    val createdAt: String = "",
    val items: List<OrderItemDto> = emptyList(),
    val payments: List<PaymentDto> = emptyList(),
    val shipment: ShipmentDto? = null
)

@Serializable
data class OrderItemDto(
    val variantId: Long,
    val productId: Long,
    val productName: String,
    val variantLabel: String = "",
    val unitPrice: Long,
    val quantity: Int,
    val rating: Int? = null
)

@Serializable
data class PaymentDto(val id: Long, val method: String, val status: String)

@Serializable
data class ShipmentDto(val carrierId: Long, val carrierName: String, val trackingCode: String)

@Serializable
data class CheckoutResponseDto(val orders: List<OrderDto>)

@Serializable
data class ReviewDto(
    val id: Long,
    val orderId: Long,
    val productId: Long,
    val variantId: Long,
    val comment: String,
    val customerName: String = "",
    val createdAt: String = ""
)

@Serializable
data class OrderAddressDto(val id: Long, val isDefault: Boolean = false)

@Serializable
data class CheckoutBody(
    val addressId: Long,
    val voucherCodes: Map<String, String>,
    val paymentMethods: Map<String, String>
)

@Serializable
data class ReasonBody(val reason: String)

@Serializable
data class RatingBody(val rating: Int)

@Serializable
data class CommentBody(val comment: String)

@Serializable
data class ShipBody(val carrierId: Long, val trackingCode: String)

@Serializable
data class AdminUserDto(
    val id: Long,
    val username: String = "",
    val email: String,
    val phone: String? = null,
    val fullName: String? = null,
    val role: String = "customer",
    val status: String = "active"
)

@Serializable
data class AdminUserPageDto(val items: List<AdminUserDto> = emptyList())

@Serializable
data class CarrierDto(val id: Long, val name: String, val isActive: Boolean = true)

@Serializable
data class CarrierBody(val name: String, val isActive: Boolean)
