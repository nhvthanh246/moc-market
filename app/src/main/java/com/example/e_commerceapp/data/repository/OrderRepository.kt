package com.example.e_commerceapp.data.repository

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.StateFlow

data class CheckoutOptions(
    val addressId: String? = null,
    val voucherCodes: Map<String, String> = emptyMap(),
    val paymentMethods: Map<String, PaymentMethod> = emptyMap()
)

const val SHIPPING_FEE: Long = 30_000

interface OrderRepository {
    val orders: StateFlow<List<Order>>
    val reviews: StateFlow<List<Review>>

    suspend fun checkout(options: CheckoutOptions = CheckoutOptions())
    suspend fun cancel(orderId: String, reason: String = "Khách hàng hủy")
    suspend fun complete(orderId: String)
    suspend fun rate(orderId: String, variantId: String, stars: Int)
    suspend fun addReview(orderId: String, variantId: String, comment: String)

    suspend fun confirm(orderId: String)
    suspend fun reject(orderId: String, reason: String)
    suspend fun ship(orderId: String, carrierId: String, trackingCode: String)
    suspend fun markDelivered(orderId: String)
    suspend fun markFailed(orderId: String)

    suspend fun refresh() {}
}
