package com.example.e_commerceapp.core.model

data class Address(
    val id: String,
    val label: String,
    val recipientName: String,
    val phone: String,
    val line: String,
    val isDefault: Boolean = false
) {
    val fullText: String
        get() = "$recipientName - $phone - $line"
}
