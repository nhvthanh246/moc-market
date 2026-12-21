package com.example.e_commerceapp.data.repository

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.StateFlow

interface ProductRepository {
    val products: StateFlow<List<Product>>
    val stockUsed: StateFlow<Map<String, Int>>
    val categories: StateFlow<List<Category>>
    val shops: StateFlow<List<Shop>>

    suspend fun refresh()

    suspend fun saveProduct(product: Product)
    suspend fun setProductStatus(productId: String, status: ProductStatus)
    suspend fun setAvailableStock(variantId: String, available: Int)
    suspend fun registerShop(ownerEmail: String, name: String, description: String)
    suspend fun updateShop(shop: Shop)

    suspend fun setShopStatus(shopId: String, status: ShopStatus)
    suspend fun saveCategory(category: Category)
}
