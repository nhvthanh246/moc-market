package com.example.e_commerceapp.ui.feature.seller

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.monthOf

const val LOW_STOCK_THRESHOLD = 5

const val DEFAULT_COMMISSION_RATE = 0.05

data class RevenueRow(val label: String, val revenue: Long, val orderCount: Int)

data class BestSeller(val productId: String, val name: String, val quantity: Int, val revenue: Long)

data class LowStockItem(val productId: String, val productName: String, val variantLabel: String, val available: Int)

fun orderRevenue(order: Order): Long = order.subtotal

fun completedOrders(orders: List<Order>): List<Order> =
    orders.filter { order -> order.status == OrderStatus.COMPLETED }

fun totalRevenue(orders: List<Order>): Long = completedOrders(orders).sumOf { order -> orderRevenue(order) }

fun dateSortKey(displayDate: String): String {
    val parts = displayDate.split("/")
    if (parts.size != 3) return displayDate
    return parts[2] + parts[1] + parts[0]
}

fun monthSortKey(month: String): String {
    val parts = month.split("/")
    if (parts.size != 2) return month
    return parts[1] + parts[0]
}

fun revenueByDay(orders: List<Order>): List<RevenueRow> {
    val groups = completedOrders(orders).groupBy { order -> order.date }
    val rows = groups.map { (date, ordersOfDay) ->
        RevenueRow(date, ordersOfDay.sumOf { order -> orderRevenue(order) }, ordersOfDay.size)
    }
    return rows.sortedByDescending { row -> dateSortKey(row.label) }
}

fun revenueByMonth(orders: List<Order>): List<RevenueRow> {
    val groups = completedOrders(orders).groupBy { order -> monthOf(order.date) }
    val rows = groups.map { (month, ordersOfMonth) ->
        RevenueRow(month, ordersOfMonth.sumOf { order -> orderRevenue(order) }, ordersOfMonth.size)
    }
    return rows.sortedByDescending { row -> monthSortKey(row.label) }
}

fun bestSellers(orders: List<Order>, limit: Int = 5): List<BestSeller> {
    val soldItems = orders
        .filter { order -> order.status != OrderStatus.CANCELLED && order.status != OrderStatus.FAILED }
        .flatMap { order -> order.items }
    val groups = soldItems.groupBy { item -> item.productId }
    val result = groups.map { (productId, items) ->
        BestSeller(
            productId = productId,
            name = items.first().name,
            quantity = items.sumOf { item -> item.quantity },
            revenue = items.sumOf { item -> item.lineTotal }
        )
    }
    return result
        .sortedWith(compareByDescending<BestSeller> { seller -> seller.quantity }.thenByDescending { seller -> seller.revenue })
        .take(limit)
}

fun lowStockItems(
    products: List<Product>,
    stockUsed: Map<String, Int>,
    threshold: Int = LOW_STOCK_THRESHOLD
): List<LowStockItem> {
    val result = mutableListOf<LowStockItem>()
    for (product in products) {
        if (product.status == ProductStatus.DISCONTINUED) continue
        for (variant in product.variants) {
            val available = variant.stock - (stockUsed[variant.id] ?: 0)
            if (available <= threshold) {
                result.add(LowStockItem(product.id, product.name, variant.label, available))
            }
        }
    }
    return result.sortedBy { item -> item.available }
}

fun cancelRate(orders: List<Order>): Double {
    if (orders.isEmpty()) return 0.0
    val cancelled = orders.count { order -> order.status == OrderStatus.CANCELLED }
    return cancelled.toDouble() / orders.size
}

fun commission(orders: List<Order>, products: List<Product>, categories: List<Category>): Long {
    var total = 0.0
    for (order in completedOrders(orders)) {
        for (item in order.items) {
            val product = products.find { product -> product.id == item.productId }
            val category = categories.find { category -> category.id == product?.categoryId }
            val rate = item.commissionRate ?: category?.commissionRate ?: DEFAULT_COMMISSION_RATE
            total += item.lineTotal * rate
        }
    }
    return Math.round(total)
}

fun percentText(rate: Double): String {
    val tenths = Math.round(rate * 1000)
    val whole = tenths / 10
    val decimal = tenths % 10
    return if (decimal == 0L) "$whole%" else "$whole,$decimal%"
}
