package com.example.e_commerceapp.customer

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.feature.catalog.*
import org.junit.Assert.*
import org.junit.Test

class CatalogFilterTest {
    private val categories = listOf(
        Category("fashion", "Thời trang"),
        Category("fashion-shoes", "Giày dép", parentId = "fashion"),
        Category("fashion-shoes-kids", "Giày trẻ em", parentId = "fashion-shoes"),
        Category("home", "Nhà cửa")
    )

    private fun product(id: String, categoryId: String, price: Long, shopId: String = "s1",
                        status: ProductStatus = ProductStatus.ACTIVE) =
        Product(id, "Sản phẩm $id", "", "Shop", 0, "", "", listOf(Variant("$id-a", "A", price, 10)),
            categoryId, shopId, status)

    private val products = listOf(
        product("1", "fashion", 200_000),
        product("2", "fashion-shoes", 500_000),
        product("3", "fashion-shoes-kids", 800_000),
        product("4", "home", 250_000)
    )

    private fun filter(
        query: String = "",
        categoryId: String? = null,
        priceRange: PriceRange = PriceRange.ALL,
        minRating: Double = 0.0,
        stats: Map<String, ProductStats> = emptyMap()
    ) = filterProducts(products, categories, stats, query, categoryId, priceRange, minRating).map { product -> product.id }

    @Test
    fun parentCategoryIncludesAllChildLevels() {
        assertEquals(setOf("fashion", "fashion-shoes", "fashion-shoes-kids"), categoryWithChildren("fashion", categories))
        assertEquals(listOf("1", "2", "3"), filter(categoryId = "fashion"))
        assertEquals(listOf("2", "3"), filter(categoryId = "fashion-shoes"))
        assertEquals(listOf("1", "2", "3", "4"), filter())
    }

    @Test
    fun priceAndNameFilters() {
        assertEquals(listOf("1", "4"), filter(priceRange = PriceRange.UNDER_300K))
        assertEquals(listOf("2"), filter(priceRange = PriceRange.FROM_300K_TO_700K))
        assertEquals(listOf("3"), filter(priceRange = PriceRange.OVER_700K))
        assertEquals(listOf("4"), filter(query = "phẩm 4"))
    }

    @Test
    fun minimumRatingExcludesUnratedProducts() {
        val stats = mapOf(
            "1" to ProductStats(averageRating = 4.5, ratingCount = 2),
            "2" to ProductStats(averageRating = 3.0, ratingCount = 1)
        )
        assertEquals(listOf("1", "2"), filter(minRating = 3.0, stats = stats))
        assertEquals(listOf("1"), filter(minRating = 4.0, stats = stats))
        assertEquals(listOf("1", "2", "3", "4"), filter(minRating = 0.0, stats = stats))
    }

    @Test
    fun customersSeeOnlyActiveProductsOfActiveShops() {
        val shops = listOf(Shop("s1", "Mở"), Shop("s2", "Chờ duyệt", status = ShopStatus.PENDING))
        val all = listOf(
            product("a", "home", 1, shopId = "s1"),
            product("b", "home", 1, shopId = "s1", status = ProductStatus.HIDDEN),
            product("c", "home", 1, shopId = "s2")
        )
        assertEquals(listOf("a"), customerVisibleProducts(all, shops).map { product -> product.id })
    }
}
