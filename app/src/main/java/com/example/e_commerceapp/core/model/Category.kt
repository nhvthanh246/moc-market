package com.example.e_commerceapp.core.model

data class Category(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val commissionRate: Double = 0.05
)
