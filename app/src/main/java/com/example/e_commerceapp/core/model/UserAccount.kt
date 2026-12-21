package com.example.e_commerceapp.core.model

data class UserAccount(
    val email: String,
    val name: String,
    val phone: String,
    val isAdmin: Boolean = false,
    val locked: Boolean = false
)
