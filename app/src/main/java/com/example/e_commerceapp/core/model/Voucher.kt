package com.example.e_commerceapp.core.model

import com.example.e_commerceapp.core.util.money

data class Voucher(
    val id: String,
    val code: String,
    val shopId: String?,
    val value: Long,
    val minOrderValue: Long = 0,
    val startDate: String,
    val endDate: String,
    val usageLimit: Int,
    val usedCount: Int = 0
) {
    val remaining: Int
        get() = usageLimit - usedCount

    fun discountFor(subtotal: Long): Long = value.coerceAtMost(subtotal).coerceAtLeast(0)

    val description: String
        get() = "Giảm " + money(value)
}
