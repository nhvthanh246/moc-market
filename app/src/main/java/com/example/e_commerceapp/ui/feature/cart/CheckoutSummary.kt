package com.example.e_commerceapp.ui.feature.cart

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.SHIPPING_FEE

data class ShopGroupSummary(
    val shopId: String,
    val shopName: String,
    val lines: List<CartItem>,
    val subtotal: Long,
    val shippingFee: Long,
    val discount: Long
) {
    val total: Long
        get() = (subtotal + shippingFee - discount).coerceAtLeast(0)
}

fun buildShopGroups(cartItems: List<CartItem>, appliedVouchers: Map<String, Voucher>): List<ShopGroupSummary> {
    val groups = mutableListOf<ShopGroupSummary>()
    for ((shopId, lines) in cartItems.groupBy { item -> item.product.shopId }) {
        val subtotal = lines.sumOf { line -> line.variant.price * line.quantity }
        val voucher = appliedVouchers[shopId]
        val discount = voucher?.discountFor(subtotal) ?: 0
        groups.add(
            ShopGroupSummary(
                shopId = shopId,
                shopName = lines.first().product.shop,
                lines = lines,
                subtotal = subtotal,
                shippingFee = SHIPPING_FEE,
                discount = discount
            )
        )
    }
    return groups
}

fun grandTotal(groups: List<ShopGroupSummary>): Long = groups.sumOf { group -> group.total }
