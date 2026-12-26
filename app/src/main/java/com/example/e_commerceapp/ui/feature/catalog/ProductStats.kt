package com.example.e_commerceapp.ui.feature.catalog

import com.example.e_commerceapp.core.model.*
import java.util.Locale

data class ProductStats(
    val averageRating: Double? = null,
    val ratingCount: Int = 0,
    val soldCount: Int = 0
)

fun buildProductStats(orders: List<Order>): Map<String, ProductStats> {
    val ratingsByProduct = mutableMapOf<String, MutableList<Int>>()
    val soldByProduct = mutableMapOf<String, Int>()
    for (order in orders) {
        for (item in order.items) {
            if (order.status != OrderStatus.CANCELLED && order.status != OrderStatus.FAILED) {
                soldByProduct[item.productId] = (soldByProduct[item.productId] ?: 0) + item.quantity
            }
            val rating = item.rating
            if (rating != null) {
                ratingsByProduct.getOrPut(item.productId) { mutableListOf() }.add(rating)
            }
        }
    }

    val productIds = ratingsByProduct.keys + soldByProduct.keys
    val result = mutableMapOf<String, ProductStats>()
    for (productId in productIds) {
        val ratings = ratingsByProduct[productId].orEmpty()
        val average = if (ratings.isEmpty()) null else ratings.average()
        result[productId] = ProductStats(
            averageRating = average,
            ratingCount = ratings.size,
            soldCount = soldByProduct[productId] ?: 0
        )
    }
    return result
}

fun ratingText(stats: ProductStats): String {
    val average = stats.averageRating
    if (average == null) return "Chưa có đánh giá"
    return "★ ${String.format(Locale.US, "%.1f", average)} (${stats.ratingCount})"
}

fun statsText(stats: ProductStats): String {
    return "${ratingText(stats)}  •  Đã bán ${stats.soldCount}"
}
