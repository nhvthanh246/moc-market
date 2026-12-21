package com.example.e_commerceapp.data.repository

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.StateFlow

interface CartRepository {
    val cart: StateFlow<List<CartItem>>
    suspend fun add(product: Product, variant: Variant): Boolean
    suspend fun changeQuantity(variantId: String, delta: Int)
    suspend fun remove(variantId: String)
    suspend fun refresh() {}
}
