package com.example.e_commerceapp.customer

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.feature.catalog.*
import org.junit.Assert.*
import org.junit.Test

class ProductStatsTest {
    private fun item(productId: String, quantity: Int, rating: Int? = null) =
        OrderItem("Sản phẩm $productId", "Tiêu chuẩn", 100_000, quantity, productId, "$productId-a", rating)

    private fun order(id: String, status: OrderStatus, vararg items: OrderItem) =
        Order(id, "Shop", "01/12/2026", status, items.toList(), "Địa chỉ", "shop-1")

    @Test
    fun averageRatingUsesOnlyRatedItems() {
        val orders = listOf(
            order("A", OrderStatus.COMPLETED, item("p1", 1, rating = 5)),
            order("B", OrderStatus.COMPLETED, item("p1", 2, rating = 4)),
            order("C", OrderStatus.COMPLETED, item("p1", 1))
        )
        val stats = buildProductStats(orders).getValue("p1")
        assertEquals(4.5, stats.averageRating!!, 0.001)
        assertEquals(2, stats.ratingCount)
        assertEquals("★ 4.5 (2)", ratingText(stats))
    }

    @Test
    fun soldCountSkipsCancelledOrders() {
        val orders = listOf(
            order("A", OrderStatus.PENDING, item("p1", 2)),
            order("B", OrderStatus.CANCELLED, item("p1", 5)),
            order("C", OrderStatus.COMPLETED, item("p1", 3), item("p2", 1))
        )
        val stats = buildProductStats(orders)
        assertEquals(5, stats.getValue("p1").soldCount)
        assertEquals(1, stats.getValue("p2").soldCount)
    }

    @Test
    fun productWithoutRatingShowsNoReviewText() {
        val stats = buildProductStats(listOf(order("A", OrderStatus.PENDING, item("p1", 1)))).getValue("p1")
        assertNull(stats.averageRating)
        assertEquals("Chưa có đánh giá", ratingText(stats))
        assertEquals("Chưa có đánh giá", ratingText(ProductStats()))
        assertTrue(buildProductStats(emptyList()).isEmpty())
    }
}
