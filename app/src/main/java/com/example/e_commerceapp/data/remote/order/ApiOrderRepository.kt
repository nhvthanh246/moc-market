package com.example.e_commerceapp.data.remote.order

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ApiOrderRepository(private val client: ApiClient, private val scope: CoroutineScope) : OrderRepository {
    private val api = client.create<OrderApi>()
    private val mutableOrders = MutableStateFlow<List<Order>>(emptyList())
    private val mutableReviews = MutableStateFlow<List<Review>>(emptyList())

    override val orders: StateFlow<List<Order>> = mutableOrders.asStateFlow()
    override val reviews: StateFlow<List<Review>> = mutableReviews.asStateFlow()

    init {
        scope.launch {
            client.session.token.collectLatest { ignoreErrors { refresh() } }
        }
    }

    override suspend fun refresh() {
        val loaded = loadOrders()
        mutableOrders.value = loaded
        mutableReviews.value = loadReviews(loaded)
    }

    private suspend fun loadOrders(): List<Order> {
        if (client.session.token.value == null) return emptyList()
        val own = client.call { loadAllPages { page, size -> api.myOrders(page, size) } }
        val shop = client.call { nullIfForbidden { loadAllPages { page, size -> api.shopOrders(page, size) } } }
        val all = client.call { nullIfForbidden { loadAllPages { page, size -> api.allOrders(page, size) } } }
        return (own + shop.orEmpty() + all.orEmpty())
            .distinctBy { order -> order.id }
            .sortedByDescending { order -> order.id }
            .map { order -> order.toOrder() }
    }

    private suspend fun loadReviews(orders: List<Order>): List<Review> {
        val latest = client.call { api.reviews(null) }
        val productIds = orders.flatMap { order -> order.items.map { item -> item.productId } }.distinct()
        val forOrders = productIds.chunked(50).flatMap { ids ->
            client.call { api.reviews(ids.joinToString(",")) }
        }
        return (latest + forOrders).distinctBy { review -> review.id }.map { review -> review.toReview() }
    }

    private suspend fun reload() = ignoreErrors { refresh() }

    override suspend fun checkout(options: CheckoutOptions) {
        val addressId = options.addressId?.toLongOrNull() ?: defaultAddressId()
        val body = CheckoutBody(
            addressId = addressId,
            voucherCodes = options.voucherCodes.mapValues { entry -> entry.value.trim() }.filterValues { code -> code.isNotEmpty() },
            paymentMethods = options.paymentMethods.mapValues { entry -> entry.value.apiValue() }
        )
        val created = client.call { api.checkout(body) }.orders
        for (order in created) {
            val payment = order.payments.maxByOrNull { item -> item.id } ?: continue
            if (payment.method != "cod" && payment.status == "pending") {
                ignoreErrors { client.call { api.pay(order.id) } }
            }
        }
        reload()
    }

    private suspend fun defaultAddressId(): Long {
        val addresses = client.call { api.addresses() }
        val address = addresses.find { item -> item.isDefault } ?: addresses.firstOrNull()
        return address?.id ?: throw IllegalStateException("Vui lòng thêm địa chỉ giao hàng trước khi đặt hàng.")
    }

    override suspend fun cancel(orderId: String, reason: String) {
        client.call { api.cancel(orderNumber(orderId), ReasonBody(reason)) }
        reload()
    }

    override suspend fun complete(orderId: String) {
        client.call { api.complete(orderNumber(orderId)) }
        reload()
    }

    override suspend fun rate(orderId: String, variantId: String, stars: Int) {
        client.call { api.rate(orderNumber(orderId), variantNumber(variantId), RatingBody(stars)) }
        reload()
    }

    override suspend fun addReview(orderId: String, variantId: String, comment: String) {
        client.call { api.addReview(orderNumber(orderId), variantNumber(variantId), CommentBody(comment.trim())) }
        reload()
    }

    override suspend fun confirm(orderId: String) {
        client.call { api.confirm(orderNumber(orderId)) }
        reload()
    }

    override suspend fun reject(orderId: String, reason: String) {
        client.call { api.reject(orderNumber(orderId), ReasonBody(reason)) }
        reload()
    }

    override suspend fun ship(orderId: String, carrierId: String, trackingCode: String) {
        val carrier = carrierId.toLongOrNull() ?: throw IllegalStateException("Đơn vị vận chuyển không hợp lệ.")
        client.call { api.ship(orderNumber(orderId), ShipBody(carrier, trackingCode.trim())) }
        reload()
    }

    override suspend fun markDelivered(orderId: String) {
        client.call { api.deliver(orderNumber(orderId)) }
        reload()
    }

    private fun variantNumber(variantId: String): Long =
        variantId.toLongOrNull() ?: throw IllegalStateException("Sản phẩm không có trong đơn.")
}
