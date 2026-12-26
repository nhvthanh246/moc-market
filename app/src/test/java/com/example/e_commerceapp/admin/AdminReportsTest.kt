package com.example.e_commerceapp.admin

import com.example.e_commerceapp.app.AppContainer
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.feature.admin.*
import org.junit.Assert.*
import org.junit.Test

class AdminReportsTest {
    private val shops = listOf(
        Shop("s1", "Shop Một"),
        Shop("s2", "Shop Hai"),
        Shop("s3", "Shop Ba")
    )
    private val categories = listOf(
        Category("c1", "Thời trang", commissionRate = 0.10),
        Category("c2", "Điện tử", commissionRate = 0.05)
    )
    private val products = listOf(
        product("p1", "Áo", "c1", "s1"),
        product("p2", "Tai nghe", "c2", "s2"),
        product("p3", "Quần", "c1", "s1")
    )

    private val orders = listOf(
        order("o1", "s1", "05/11/2026", OrderStatus.COMPLETED, item("p1", "Áo", 100_000, 2)),
        order("o2", "s2", "20/11/2026", OrderStatus.COMPLETED, item("p2", "Tai nghe", 500_000, 1)),
        order("o3", "s1", "01/12/2026", OrderStatus.COMPLETED, item("p3", "Quần", 50_000, 3), item("p1", "Áo", 100_000, 1)),
        order("o4", "s2", "02/12/2026", OrderStatus.CANCELLED, item("p2", "Tai nghe", 500_000, 1)),
        order("o5", "s3", "03/12/2026", OrderStatus.PENDING, item("p2", "Tai nghe", 500_000, 1)),
        order("o6", "s2", "15/12/2025", OrderStatus.COMPLETED, item("p2", "Tai nghe", 500_000, 2))
    )

    @Test
    fun revenueCountsOnlyCompletedOrdersSubtotal() {
        assertEquals(1_950_000L, totalRevenue(orders))
        assertEquals(250_000L, revenueInMonth(orders, "12/2026"))
        assertEquals(700_000L, revenueInMonth(orders, "11/2026"))
    }

    @Test
    fun revenueByShopIsSortedDescending() {
        val rows = revenueByShop(orders, shops)
        assertEquals(listOf(AmountRow("Shop Hai", 1_500_000), AmountRow("Shop Một", 450_000)), rows)
    }

    @Test
    fun revenueByCategoryUsesProductCategory() {
        val rows = revenueByCategory(orders, products, categories)
        assertEquals(listOf(AmountRow("Điện tử", 1_500_000), AmountRow("Thời trang", 450_000)), rows)
    }

    @Test
    fun revenueByMonthIsChronological() {
        val rows = revenueByMonth(orders)
        assertEquals(listOf("12/2025", "11/2026", "12/2026"), rows.map { row -> row.label })
        assertEquals(listOf(1_000_000L, 700_000L, 250_000L), rows.map { row -> row.amount })
    }

    @Test
    fun commissionUsesCategoryRateAndIgnoresUnfinishedOrders() {
        assertEquals(120_000L, totalCommission(orders, products, categories))
        assertEquals(0L, commissionOfOrder(orders[3], products, categories))
        val byShop = commissionByShop(orders, shops, products, categories)
        assertEquals(listOf(AmountRow("Shop Hai", 75_000), AmountRow("Shop Một", 45_000)), byShop)
    }

    @Test
    fun commissionPrefersRateSnapshotOfOrderItem() {
        val snapshot = item("p1", "Áo", 100_000, 2).copy(commissionRate = 0.02)
        val completed = order("o9", "s1", "05/12/2026", OrderStatus.COMPLETED, snapshot)
        assertEquals(4_000L, commissionOfOrder(completed, products, categories))
    }

    @Test
    fun failedOrdersAreNotRevenueOrCancellations() {
        val failed = order("o10", "s1", "05/12/2026", OrderStatus.FAILED, item("p1", "Áo", 100_000, 1))
        assertEquals(totalRevenue(orders), totalRevenue(orders + failed))
        assertEquals(0L, commissionOfOrder(failed, products, categories))
        assertEquals(1, overallCancelRate(orders + failed).cancelled)
    }

    @Test
    fun cancelRateOverallAndPerShop() {
        val overall = overallCancelRate(orders)
        assertEquals(1, overall.cancelled)
        assertEquals(6, overall.total)
        val byShop = cancelRateByShop(orders, shops)
        val shopTwo = byShop.first { row -> row.label == "Shop Hai" }
        assertEquals(1, shopTwo.cancelled)
        assertEquals(3, shopTwo.total)
        assertEquals("Shop Hai", byShop.first().label)
        assertEquals(0.0, CancelRateRow("Trống", 0, 0).rate, 0.0)
    }

    @Test
    fun topShopsAndProductsAreLimited() {
        assertEquals("Shop Hai", topShops(orders, shops, limit = 1).single().label)
        val top = topProducts(orders)
        assertEquals(listOf("p2", "p1", "p3"), top.map { sales -> sales.productId })
        assertEquals(3, top.first().quantity)
        assertEquals(1_500_000L, top.first().revenue)
        assertEquals(2, topProducts(orders, limit = 2).size)
    }

    @Test
    fun emptyOrdersGiveEmptyReports() {
        assertEquals(0L, totalRevenue(emptyList()))
        assertTrue(revenueByShop(emptyList(), shops).isEmpty())
        assertTrue(topProducts(emptyList()).isEmpty())
        assertEquals(0.0, overallCancelRate(emptyList()).rate, 0.0)
    }

    @Test
    fun percentTextFormatsRates() {
        assertEquals("5%", percentText(0.05))
        assertEquals("5.5%", percentText(0.055))
        assertEquals("33.3%", percentText(1.0 / 3))
    }

    @Test
    fun reportsWorkOnSeedData() {
        val container = AppContainer()
        val seedOrders = container.orders.orders.value
        val seedProducts = container.products.products.value
        val seedCategories = container.products.categories.value
        assertEquals(879_000L, totalRevenue(seedOrders))
        assertEquals(11_340L + 27_600L, totalCommission(seedOrders, seedProducts, seedCategories))
        assertEquals(1, overallCancelRate(seedOrders).cancelled)
    }

    private fun product(id: String, name: String, categoryId: String, shopId: String) =
        Product(id, name, "", "", 0, "", "5", listOf(Variant("$id-a", "A", 1, 1)), categoryId, shopId)

    private fun item(productId: String, name: String, price: Long, quantity: Int) =
        OrderItem(name, "A", price, quantity, productId, "$productId-a")

    private fun order(id: String, shopId: String, date: String, status: OrderStatus, vararg items: OrderItem) =
        Order(id, shops.first { shop -> shop.id == shopId }.name, date, status, items.toList(), "Địa chỉ", shopId,
            shippingFee = 30_000)
}
