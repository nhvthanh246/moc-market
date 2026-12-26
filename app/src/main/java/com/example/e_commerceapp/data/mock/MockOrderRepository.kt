package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.todayDisplay
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.flow.asStateFlow

class MockOrderRepository(
    private val store: MockStore,
    private val vouchers: VoucherRepository
) : OrderRepository {
    override val orders = store.orders.asStateFlow()
    override val reviews = store.reviews.asStateFlow()

    override suspend fun checkout(options: CheckoutOptions) {
        val cartItems = store.cart.value
        if (cartItems.isEmpty()) return

        check(cartItems.all { item -> item.quantity <= store.available(item.variant) }) {
            "Số lượng vượt quá tồn kho."
        }
        val address = if (options.addressId == null) {
            store.addresses.value.find { item -> item.isDefault }
        } else {
            store.addresses.value.find { item -> item.id == options.addressId }
        }
        val addressText = address?.line ?: store.account.value.profile.address

        val itemsByShop = cartItems.groupBy { item -> item.product.shopId }
        val appliedVouchers = mutableMapOf<String, Voucher>()
        for ((shopId, shopItems) in itemsByShop) {
            val code = options.voucherCodes[shopId]?.trim().orEmpty()
            if (code.isNotEmpty()) {
                val subtotal = shopItems.sumOf { item -> item.variant.price * item.quantity }
                appliedVouchers[shopId] = vouchers.validate(code, shopId, subtotal)
            }
        }
        for ((voucherId, uses) in appliedVouchers.values.groupingBy { voucher -> voucher.id }.eachCount()) {
            val voucher = appliedVouchers.values.first { item -> item.id == voucherId }
            check(uses <= voucher.remaining) { "Voucher ${voucher.code} không đủ lượt cho $uses đơn." }
        }

        val newOrders = mutableListOf<Order>()
        for ((shopId, shopItems) in itemsByShop) {
            val orderItems = shopItems.map { item ->
                OrderItem(
                    name = item.product.name,
                    variant = item.variant.label,
                    unitPrice = item.variant.price,
                    quantity = item.quantity,
                    productId = item.product.id,
                    variantId = item.variant.id
                )
            }
            val subtotal = orderItems.sumOf { item -> item.lineTotal }
            val voucher = appliedVouchers[shopId]
            val method = options.paymentMethods[shopId] ?: PaymentMethod.COD
            newOrders.add(
                Order(
                    id = "DH" + store.nextOrderNumber++,
                    shop = shopItems.first().product.shop,
                    date = todayDisplay(),
                    status = OrderStatus.PENDING,
                    items = orderItems,
                    address = addressText,
                    shopId = shopId,
                    customerEmail = store.currentEmail,
                    shippingFee = SHIPPING_FEE,
                    discount = voucher?.discountFor(subtotal) ?: 0,
                    voucherCode = voucher?.code,
                    paymentMethod = method,
                    paymentStatus = if (method == PaymentMethod.COD) PaymentStatus.PENDING else PaymentStatus.SUCCEEDED
                )
            )
        }

        val updatedStock = store.stockUsed.value.toMutableMap()
        for (item in cartItems) {
            val variantId = item.variant.id
            updatedStock[variantId] = (updatedStock[variantId] ?: 0) + item.quantity
        }
        store.stockUsed.value = updatedStock
        changeVoucherUsage(appliedVouchers.values.map { voucher -> voucher.code }, +1)
        store.orders.value = newOrders + store.orders.value
        store.cart.value = emptyList()
    }

    override suspend fun cancel(orderId: String, reason: String) {
        val order = findOrder(orderId)
        if (!order.status.canCancel) return
        cancelOrder(order, reason)
    }

    override suspend fun reject(orderId: String, reason: String) {
        val order = findOrder(orderId)
        check(order.status == OrderStatus.PENDING) { "Chỉ từ chối được đơn đang chờ xác nhận." }
        check(reason.isNotBlank()) { "Vui lòng nhập lý do từ chối." }
        cancelOrder(order, reason)
    }

    override suspend fun confirm(orderId: String) {
        updateOrder(orderId) { order ->
            if (order.status == OrderStatus.PENDING) order.copy(status = OrderStatus.CONFIRMED) else order
        }
    }

    override suspend fun ship(orderId: String, carrierId: String, trackingCode: String) {
        val order = findOrder(orderId)
        check(order.status == OrderStatus.CONFIRMED) { "Chỉ bàn giao được đơn đã xác nhận." }
        check(trackingCode.isNotBlank()) { "Vui lòng nhập mã vận đơn." }
        check(store.orders.value.none { item -> item.shipment?.trackingCode == trackingCode }) {
            "Mã vận đơn đã tồn tại."
        }
        val carrier = store.carriers.value.find { item -> item.id == carrierId }
        checkNotNull(carrier) { "Đơn vị vận chuyển không hợp lệ." }
        updateOrder(orderId) { current ->
            current.copy(status = OrderStatus.SHIPPING, shipment = Shipment(carrier.id, carrier.name, trackingCode))
        }
    }

    override suspend fun markDelivered(orderId: String) {
        check(findOrder(orderId).status == OrderStatus.SHIPPING) { "Đơn chưa ở trạng thái Đang giao." }
        updateOrder(orderId) { order -> order.copy(status = OrderStatus.DELIVERED) }
    }

    override suspend fun markFailed(orderId: String) {
        val order = findOrder(orderId)
        check(order.status == OrderStatus.SHIPPING) { "Đơn chưa ở trạng thái Đang giao." }
        restoreStock(order)
        updateOrder(orderId) { current -> current.copy(status = OrderStatus.FAILED) }
    }

    override suspend fun complete(orderId: String) {
        check(findOrder(orderId).status == OrderStatus.DELIVERED) { "Đơn chưa được giao." }
        updateOrder(orderId) { order ->
            order.copy(status = OrderStatus.COMPLETED, paymentStatus = PaymentStatus.SUCCEEDED)
        }
    }

    override suspend fun rate(orderId: String, variantId: String, stars: Int) {
        val order = findOrder(orderId)
        check(order.status == OrderStatus.COMPLETED) { "Chỉ đánh giá được đơn đã hoàn thành." }
        check(stars in 1..5) { "Số sao phải từ 1 đến 5." }
        val item = order.items.find { item -> item.variantId == variantId }
        checkNotNull(item) { "Sản phẩm không có trong đơn." }
        check(item.rating == null) { "Bạn đã chấm sao sản phẩm này." }
        updateOrder(orderId) { current ->
            current.copy(items = current.items.map { line ->
                if (line.variantId == variantId) line.copy(rating = stars) else line
            })
        }
    }

    override suspend fun addReview(orderId: String, variantId: String, comment: String) {
        val order = findOrder(orderId)
        check(order.status == OrderStatus.COMPLETED) { "Chỉ đánh giá được đơn đã hoàn thành." }
        check(comment.isNotBlank()) { "Vui lòng nhập nội dung đánh giá." }
        val item = order.items.find { item -> item.variantId == variantId }
        checkNotNull(item) { "Sản phẩm không có trong đơn." }
        val review = Review(
            id = store.newId("rv"),
            orderId = orderId,
            productId = item.productId,
            variantId = variantId,
            authorName = store.account.value.profile.name,
            comment = comment.trim(),
            date = todayDisplay()
        )
        store.reviews.value = listOf(review) + store.reviews.value
    }

    private fun findOrder(orderId: String): Order {
        return checkNotNull(store.orders.value.find { order -> order.id == orderId }) { "Không tìm thấy đơn hàng." }
    }

    private fun updateOrder(orderId: String, change: (Order) -> Order) {
        store.orders.value = store.orders.value.map { order -> if (order.id == orderId) change(order) else order }
    }

    private fun cancelOrder(order: Order, reason: String) {
        restoreStock(order)
        order.voucherCode?.let { code -> changeVoucherUsage(listOf(code), -1) }
        val payment = if (order.paymentStatus == PaymentStatus.SUCCEEDED) PaymentStatus.SUCCEEDED else PaymentStatus.FAILED
        updateOrder(order.id) { current ->
            current.copy(status = OrderStatus.CANCELLED, paymentStatus = payment)
        }
    }

    private fun restoreStock(order: Order) {
        val updatedStock = store.stockUsed.value.toMutableMap()
        for (item in order.items) {
            val usedQuantity = updatedStock[item.variantId] ?: 0
            updatedStock[item.variantId] = (usedQuantity - item.quantity).coerceAtLeast(0)
        }
        store.stockUsed.value = updatedStock
    }

    private fun changeVoucherUsage(codes: List<String>, delta: Int) {
        store.vouchers.value = store.vouchers.value.map { voucher ->
            val uses = codes.count { code -> code.equals(voucher.code, ignoreCase = true) }
            if (uses == 0) voucher
            else voucher.copy(usedCount = (voucher.usedCount + delta * uses).coerceIn(0, voucher.usageLimit))
        }
    }
}
