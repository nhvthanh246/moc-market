package com.example.e_commerceapp.ui.feature.admin

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.monthOf

data class AmountRow(val label: String, val amount: Long)

data class CancelRateRow(val label: String, val cancelled: Int, val total: Int) {
    val rate: Double
        get() = if (total == 0) 0.0 else cancelled.toDouble() / total
}

data class ProductSales(val productId: String, val name: String, val quantity: Int, val revenue: Long)

fun completedOrders(orders: List<Order>): List<Order> =
    orders.filter { order -> order.status == OrderStatus.COMPLETED }

fun totalRevenue(orders: List<Order>): Long =
    completedOrders(orders).sumOf { order -> order.subtotal }

fun revenueInMonth(orders: List<Order>, month: String): Long =
    completedOrders(orders)
        .filter { order -> monthOf(order.date) == month }
        .sumOf { order -> order.subtotal }

fun revenueByShop(orders: List<Order>, shops: List<Shop>): List<AmountRow> {
    val totals = mutableMapOf<String, Long>()
    for (order in completedOrders(orders)) {
        totals[order.shopId] = (totals[order.shopId] ?: 0L) + order.subtotal
    }
    return totals.map { (shopId, amount) -> AmountRow(shopName(shopId, shops, orders), amount) }
        .sortedByDescending { row -> row.amount }
}

fun revenueByCategory(orders: List<Order>, products: List<Product>, categories: List<Category>): List<AmountRow> {
    val totals = mutableMapOf<String, Long>()
    for (order in completedOrders(orders)) {
        for (item in order.items) {
            val category = categoryOfProduct(item.productId, products, categories)
            val label = category?.name ?: "Khác"
            totals[label] = (totals[label] ?: 0L) + item.lineTotal
        }
    }
    return totals.map { (label, amount) -> AmountRow(label, amount) }
        .sortedByDescending { row -> row.amount }
}

fun revenueByMonth(orders: List<Order>): List<AmountRow> {
    val totals = mutableMapOf<String, Long>()
    for (order in completedOrders(orders)) {
        val month = monthOf(order.date)
        totals[month] = (totals[month] ?: 0L) + order.subtotal
    }
    return totals.map { (month, amount) -> AmountRow(month, amount) }
        .sortedBy { row -> row.label.substringAfter("/") + "/" + row.label.substringBefore("/") }
}

fun commissionOfOrder(order: Order, products: List<Product>, categories: List<Category>): Long {
    if (order.status != OrderStatus.COMPLETED) return 0
    var commission = 0L
    for (item in order.items) {
        val rate = item.commissionRate ?: categoryOfProduct(item.productId, products, categories)?.commissionRate ?: 0.0
        commission += Math.round(item.lineTotal * rate)
    }
    return commission
}

fun totalCommission(orders: List<Order>, products: List<Product>, categories: List<Category>): Long =
    orders.sumOf { order -> commissionOfOrder(order, products, categories) }

fun commissionByShop(
    orders: List<Order>,
    shops: List<Shop>,
    products: List<Product>,
    categories: List<Category>
): List<AmountRow> {
    val totals = mutableMapOf<String, Long>()
    for (order in completedOrders(orders)) {
        totals[order.shopId] = (totals[order.shopId] ?: 0L) + commissionOfOrder(order, products, categories)
    }
    return totals.map { (shopId, amount) -> AmountRow(shopName(shopId, shops, orders), amount) }
        .sortedByDescending { row -> row.amount }
}

fun overallCancelRate(orders: List<Order>): CancelRateRow {
    val cancelled = orders.count { order -> order.status == OrderStatus.CANCELLED }
    return CancelRateRow("Toàn sàn", cancelled, orders.size)
}

fun cancelRateByShop(orders: List<Order>, shops: List<Shop>): List<CancelRateRow> {
    val rows = mutableListOf<CancelRateRow>()
    for ((shopId, shopOrders) in orders.groupBy { order -> order.shopId }) {
        val cancelled = shopOrders.count { order -> order.status == OrderStatus.CANCELLED }
        rows.add(CancelRateRow(shopName(shopId, shops, orders), cancelled, shopOrders.size))
    }
    return rows.sortedByDescending { row -> row.rate }
}

fun topShops(orders: List<Order>, shops: List<Shop>, limit: Int = 5): List<AmountRow> =
    revenueByShop(orders, shops).take(limit)

fun topProducts(orders: List<Order>, limit: Int = 5): List<ProductSales> {
    val sales = mutableMapOf<String, ProductSales>()
    for (order in completedOrders(orders)) {
        for (item in order.items) {
            val old = sales[item.productId] ?: ProductSales(item.productId, item.name, 0, 0)
            sales[item.productId] = old.copy(
                quantity = old.quantity + item.quantity,
                revenue = old.revenue + item.lineTotal
            )
        }
    }
    return sales.values
        .sortedWith(compareByDescending<ProductSales> { it.quantity }.thenByDescending { it.revenue })
        .take(limit)
}

fun percentText(rate: Double): String {
    val percent = Math.round(rate * 1000) / 10.0
    return if (percent % 1.0 == 0.0) "${percent.toLong()}%" else "$percent%"
}

private fun categoryOfProduct(productId: String, products: List<Product>, categories: List<Category>): Category? {
    val product = products.find { item -> item.id == productId } ?: return null
    return categories.find { category -> category.id == product.categoryId }
}

private fun shopName(shopId: String, shops: List<Shop>, orders: List<Order>): String {
    val shop = shops.find { item -> item.id == shopId }
    if (shop != null) return shop.name
    return orders.find { order -> order.shopId == shopId }?.shop ?: shopId
}
