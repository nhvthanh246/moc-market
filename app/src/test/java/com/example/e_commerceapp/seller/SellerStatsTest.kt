package com.example.e_commerceapp.seller

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.feature.seller.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SellerStatsTest {
    private fun order(
        id: String,
        date: String,
        status: OrderStatus,
        items: List<OrderItem>,
        discount: Long = 0
    ) = Order(
        id = id,
        shop = "Mộc Studio",
        date = date,
        status = status,
        items = items,
        address = "Địa chỉ",
        shopId = "shop-moc",
        shippingFee = 30_000,
        discount = discount
    )

    private fun item(productId: String, name: String, price: Long, quantity: Int) =
        OrderItem(name, "Tiêu chuẩn", price, quantity, productId, "$productId-a")

    private val orders = listOf(
        order("A", "25/11/2026", OrderStatus.COMPLETED, listOf(item("2", "Túi tote", 100_000, 2)), discount = 20_000),
        order("B", "25/11/2026", OrderStatus.COMPLETED, listOf(item("7", "Áo sơ mi", 300_000, 1))),
        order("C", "03/12/2026", OrderStatus.COMPLETED, listOf(item("2", "Túi tote", 100_000, 1))),
        order("D", "05/12/2026", OrderStatus.SHIPPING, listOf(item("2", "Túi tote", 100_000, 3))),
        order("E", "06/12/2026", OrderStatus.CANCELLED, listOf(item("7", "Áo sơ mi", 300_000, 5)))
    )

    @Test
    fun revenueCountsOnlyCompletedOrdersWithoutShippingFee() {
        assertEquals(600_000L, totalRevenue(orders))
    }

    @Test
    fun revenueByDayGroupsAndSortsNewestFirst() {
        val rows = revenueByDay(orders)
        assertEquals(listOf("03/12/2026", "25/11/2026"), rows.map { row -> row.label })
        assertEquals(100_000L, rows[0].revenue)
        assertEquals(500_000L, rows[1].revenue)
        assertEquals(2, rows[1].orderCount)
    }

    @Test
    fun revenueByMonthSortsAcrossYears() {
        val withOldYear = orders + order("F", "15/01/2025", OrderStatus.COMPLETED, listOf(item("2", "Túi tote", 50_000, 1)))
        val rows = revenueByMonth(withOldYear)
        assertEquals(listOf("12/2026", "11/2026", "01/2025"), rows.map { row -> row.label })
        assertEquals(500_000L, rows[1].revenue)
    }

    @Test
    fun bestSellersSkipFailedDeliveries() {
        val failed = order("F", "07/12/2026", OrderStatus.FAILED, listOf(item("7", "Áo sơ mi", 300_000, 9)))
        assertEquals(bestSellers(orders), bestSellers(orders + failed))
    }

    @Test
    fun bestSellersSkipCancelledOrders() {
        val best = bestSellers(orders)
        assertEquals("2", best[0].productId)
        assertEquals(6, best[0].quantity)
        assertEquals(600_000L, best[0].revenue)
        assertEquals("7", best[1].productId)
        assertEquals(1, best[1].quantity)
    }

    @Test
    fun cancelRateIsCancelledOverAllOrders() {
        assertEquals(0.2, cancelRate(orders), 0.0001)
        assertEquals(0.0, cancelRate(emptyList()), 0.0)
        assertEquals("20%", percentText(0.2))
        assertEquals("12,5%", percentText(0.125))
    }

    @Test
    fun lowStockUsesAvailableAndSkipsDiscontinued() {
        val products = listOf(
            product("1", ProductStatus.ACTIVE, Variant("1-a", "Nhỏ", 10_000, 10), Variant("1-b", "Lớn", 10_000, 20)),
            product("2", ProductStatus.HIDDEN, Variant("2-a", "Tiêu chuẩn", 10_000, 3)),
            product("3", ProductStatus.DISCONTINUED, Variant("3-a", "Tiêu chuẩn", 10_000, 0))
        )
        val low = lowStockItems(products, mapOf("1-a" to 6, "1-b" to 15))
        assertEquals(listOf(3, 4, 5), low.map { item -> item.available })
        assertTrue(low.none { item -> item.productId == "3" })
    }

    @Test
    fun commissionUsesCategoryRate() {
        val categories = listOf(Category("fashion", "Thời trang", commissionRate = 0.1))
        val products = listOf(
            product("2", ProductStatus.ACTIVE, Variant("2-a", "Tiêu chuẩn", 100_000, 10), categoryId = "fashion"),
            product("7", ProductStatus.ACTIVE, Variant("7-a", "Tiêu chuẩn", 300_000, 10), categoryId = "unknown")
        )
        assertEquals(45_000L, commission(orders, products, categories))
    }

    @Test
    fun findShopIgnoresEmailCase() {
        val shops = listOf(Shop("shop-moc", "Mộc Studio", ownerEmail = "minhanh@example.com"))
        assertEquals("shop-moc", findShopOf(shops, "MinhAnh@Example.com")?.id)
        assertNull(findShopOf(shops, "khac@example.com"))
    }

    @Test
    fun isoDateCheck() {
        assertTrue(isIsoDate("2026-12-31"))
        assertFalse(isIsoDate("31/12/2026"))
        assertFalse(isIsoDate("2026-1-5"))
    }

    @Test
    fun categoryTreePutsChildrenUnderParent() {
        val categories = listOf(
            Category("fashion", "Thời trang"),
            Category("home", "Nhà cửa"),
            Category("fashion-women", "Áo nữ", parentId = "fashion")
        )
        val tree = categoryTree(categories)
        assertEquals(listOf("fashion", "fashion-women", "home"), tree.map { option -> option.category.id })
        assertEquals(listOf(0, 1, 0), tree.map { option -> option.depth })
    }

    private fun product(id: String, status: ProductStatus, vararg variants: Variant, categoryId: String = "fashion") =
        Product(id, "Sản phẩm $id", "Thời trang", "Mộc Studio", 0, "", "5.0", variants.toList(), categoryId, "shop-moc", status)
}
