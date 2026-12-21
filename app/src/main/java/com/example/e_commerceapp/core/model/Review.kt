package com.example.e_commerceapp.core.model

data class Review(
    val id: String,
    val orderId: String,
    val productId: String,
    val variantId: String,
    val authorName: String,
    val comment: String,
    val date: String
)
