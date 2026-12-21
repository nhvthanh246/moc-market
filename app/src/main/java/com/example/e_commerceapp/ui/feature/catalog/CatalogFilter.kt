package com.example.e_commerceapp.ui.feature.catalog

import com.example.e_commerceapp.core.model.*

enum class PriceRange(val label: String, val minPrice: Long, val maxPrice: Long?) {
    ALL("Mọi mức giá", 0, null),
    UNDER_300K("Dưới 300k", 0, 300_000),
    FROM_300K_TO_700K("300k – 700k", 300_000, 700_000),
    OVER_700K("Trên 700k", 700_000, null)
}

val ratingFilterOptions = listOf(0.0, 3.0, 4.0, 4.5)

fun ratingFilterLabel(minRating: Double): String {
    return if (minRating == 0.0) "Mọi đánh giá" else "Từ $minRating★"
}

fun customerVisibleProducts(products: List<Product>, shops: List<Shop>): List<Product> {
    val activeShopIds = shops.filter { shop -> shop.status == ShopStatus.ACTIVE }.map { shop -> shop.id }
    return products.filter { product ->
        product.status == ProductStatus.ACTIVE && product.shopId in activeShopIds
    }
}

fun categoryWithChildren(categoryId: String, categories: List<Category>): Set<String> {
    val result = mutableSetOf(categoryId)
    var addedSomething = true
    while (addedSomething) {
        addedSomething = false
        for (category in categories) {
            val parentId = category.parentId
            if (parentId != null && parentId in result && category.id !in result) {
                result.add(category.id)
                addedSomething = true
            }
        }
    }
    return result
}

fun displayPrice(product: Product): Long = product.variants.firstOrNull()?.price ?: 0

fun filterProducts(
    products: List<Product>,
    categories: List<Category>,
    stats: Map<String, ProductStats>,
    query: String,
    categoryId: String?,
    priceRange: PriceRange,
    minRating: Double
): List<Product> {
    val allowedCategories = if (categoryId == null) null else categoryWithChildren(categoryId, categories)
    return products.filter { product ->
        val matchesQuery = product.name.contains(query.trim(), ignoreCase = true)
        val matchesCategory = allowedCategories == null || product.categoryId in allowedCategories

        val price = displayPrice(product)
        val maxPrice = priceRange.maxPrice
        val matchesPrice = price >= priceRange.minPrice && (maxPrice == null || price < maxPrice)

        val average = stats[product.id]?.averageRating
        val matchesRating = minRating == 0.0 || (average != null && average >= minRating)

        matchesQuery && matchesCategory && matchesPrice && matchesRating
    }
}
