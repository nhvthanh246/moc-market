package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.flow.asStateFlow

class MockCartRepository(private val store: MockStore) : CartRepository {
    override val cart = store.cart.asStateFlow()

    override suspend fun add(product: Product, variant: Variant): Boolean {
        val currentItems = store.cart.value
        val existingItem = currentItems.find { item -> item.variant.id == variant.id }
        val currentQuantity = existingItem?.quantity ?: 0
        if (currentQuantity >= store.available(variant)) {
            return false
        }

        if (existingItem == null) {
            store.cart.value = currentItems + CartItem(product, variant, 1)
        } else {
            store.cart.value = currentItems.map { item ->
                if (item.variant.id == variant.id) {
                    item.copy(quantity = item.quantity + 1)
                } else {
                    item
                }
            }
        }
        return true
    }

    override suspend fun changeQuantity(variantId: String, delta: Int) {
        val updatedItems = store.cart.value.map { item ->
            if (item.variant.id == variantId) {
                val newQuantity = (item.quantity + delta).coerceAtMost(store.available(item.variant))
                item.copy(quantity = newQuantity)
            } else {
                item
            }
        }
        store.cart.value = updatedItems.filter { item -> item.quantity > 0 }
    }

    override suspend fun remove(variantId: String) {
        store.cart.value = store.cart.value.filterNot { item -> item.variant.id == variantId }
    }
}
