package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.MutableStateFlow

class MockStore {
    internal val products = MutableStateFlow(MockData.products())
    internal val categories = MutableStateFlow(MockData.categories)
    internal val shops = MutableStateFlow(MockData.shops)
    internal val cart = MutableStateFlow<List<CartItem>>(emptyList())
    internal val orders = MutableStateFlow(MockData.orders())
    internal val reviews = MutableStateFlow(MockData.reviews())
    internal val account = MutableStateFlow(AccountState())
    internal val addresses = MutableStateFlow(MockData.addresses())
    internal val addressBooks = MockData.users().associate { user ->
        user.email.lowercase() to MockData.addresses()
    }.toMutableMap()
    internal val vouchers = MutableStateFlow(MockData.vouchers())
    internal val carriers = MutableStateFlow(MockData.carriers())
    internal val users = MutableStateFlow(MockData.users())
    internal val stockUsed = MutableStateFlow<Map<String, Int>>(emptyMap())
    internal var password = MockData.DEMO_PASSWORD
    internal var nextOrderNumber = 1002
    private var nextId = 100

    internal fun available(variant: Variant): Int {
        val usedQuantity = stockUsed.value[variant.id] ?: 0
        return variant.stock - usedQuantity
    }

    internal fun newId(prefix: String): String {
        nextId++
        return "$prefix-$nextId"
    }

    internal val currentEmail: String
        get() = account.value.profile.email
}
