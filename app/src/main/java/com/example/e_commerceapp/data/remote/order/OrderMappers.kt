package com.example.e_commerceapp.data.remote.order

import com.example.e_commerceapp.core.model.*
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

fun orderCode(id: Long): String = "DH$id"

fun orderNumber(orderId: String): Long =
    orderId.removePrefix("DH").toLongOrNull() ?: throw IllegalStateException("Mã đơn hàng không hợp lệ.")

fun orderDate(isoUtc: String, timeZone: TimeZone = TimeZone.getDefault()): String {
    if (isoUtc.length < 19) return ""
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    parser.timeZone = TimeZone.getTimeZone("UTC")
    val date = try {
        parser.parse(isoUtc.substring(0, 19))
    } catch (exception: ParseException) {
        null
    } ?: return ""
    val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    formatter.timeZone = timeZone
    return formatter.format(date)
}

fun orderStatusOf(value: String): OrderStatus =
    OrderStatus.entries.find { status -> status.name.equals(value, ignoreCase = true) } ?: OrderStatus.PENDING

fun paymentMethodOf(value: String): PaymentMethod =
    PaymentMethod.entries.find { method -> method.name.equals(value, ignoreCase = true) } ?: PaymentMethod.COD

fun paymentStatusOf(value: String): PaymentStatus =
    PaymentStatus.entries.find { status -> status.name.equals(value, ignoreCase = true) } ?: PaymentStatus.PENDING

fun PaymentMethod.apiValue(): String = name.lowercase(Locale.US)

fun OrderDto.toOrder(timeZone: TimeZone = TimeZone.getDefault(), imageUrl: (String?) -> String? = { it }): Order {
    val payment = payments.maxByOrNull { item -> item.id }
    return Order(
        id = orderCode(id),
        shop = shopName,
        date = orderDate(createdAt, timeZone),
        status = orderStatusOf(status),
        items = items.map { item ->
            OrderItem(
                name = item.productName,
                variant = item.variantLabel,
                unitPrice = item.unitPrice,
                quantity = item.quantity,
                productId = item.productId.toString(),
                variantId = item.variantId.toString(),
                rating = item.rating,
                imageUrl = imageUrl(item.imageUrl),
                commissionRate = item.commissionRate
            )
        },
        address = shippingAddress,
        shopId = shopId.toString(),
        customerEmail = customerEmail.orEmpty(),
        shippingFee = shippingFee,
        discount = discountAmount,
        voucherCode = voucherCode,
        paymentMethod = payment?.let { item -> paymentMethodOf(item.method) } ?: PaymentMethod.COD,
        paymentStatus = payment?.let { item -> paymentStatusOf(item.status) } ?: PaymentStatus.PENDING,
        shipment = shipment?.let { item -> Shipment(item.carrierId.toString(), item.carrierName, item.trackingCode) }
    )
}

fun ReviewDto.toReview(timeZone: TimeZone = TimeZone.getDefault()): Review = Review(
    id = id.toString(),
    orderId = orderCode(orderId),
    productId = productId.toString(),
    variantId = variantId.toString(),
    authorName = customerName,
    comment = comment,
    date = orderDate(createdAt, timeZone)
)

fun AdminUserDto.toUserAccount(): UserAccount = UserAccount(
    email = email,
    name = fullName?.takeIf { name -> name.isNotBlank() } ?: username,
    phone = phone.orEmpty(),
    isAdmin = role == "admin",
    locked = status == "locked"
)

fun CarrierDto.toCarrier(): ShippingCarrier = ShippingCarrier(id.toString(), name)
