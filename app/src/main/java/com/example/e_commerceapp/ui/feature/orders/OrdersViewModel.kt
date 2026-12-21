package com.example.e_commerceapp.ui.feature.orders

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import com.example.e_commerceapp.ui.common.ActionViewModel

class OrdersViewModel(private val repository: OrderRepository) : ActionViewModel() {
    val orders = repository.orders
    val reviews = repository.reviews

    fun cancel(orderId: String) {
        runAction { repository.cancel(orderId) }
    }

    fun complete(orderId: String) {
        runAction { repository.complete(orderId) }
    }

    fun rate(orderId: String, variantId: String, stars: Int) {
        runAction { repository.rate(orderId, variantId, stars) }
    }

    fun addReview(orderId: String, variantId: String, comment: String, onSuccess: () -> Unit) {
        runAction {
            repository.addReview(orderId, variantId, comment)
            onSuccess()
        }
    }
}

fun customerOrders(orders: List<Order>, email: String): List<Order> {
    if (email.isBlank()) return emptyList()
    return orders.filter { order -> order.customerEmail.equals(email, ignoreCase = true) }
}
