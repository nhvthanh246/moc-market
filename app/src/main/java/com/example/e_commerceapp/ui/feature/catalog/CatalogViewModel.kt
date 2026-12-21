package com.example.e_commerceapp.ui.feature.catalog

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import com.example.e_commerceapp.ui.common.ActionViewModel

class CatalogViewModel(private val repository: ProductRepository) : ActionViewModel() {
    val products = repository.products
    val stockUsed = repository.stockUsed
    val categories = repository.categories
    val shops = repository.shops

    init { refresh() }

    fun refresh() {
        runAction { repository.refresh() }
    }

    fun available(variant: Variant): Int {
        val usedQuantity = stockUsed.value[variant.id] ?: 0
        return variant.stock - usedQuantity
    }
}
