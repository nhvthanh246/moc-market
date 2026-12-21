package com.example.e_commerceapp.core.model

enum class DiscountType { FIXED, PERCENT }

data class Voucher(
    val id: String,
    val code: String,
    val shopId: String?,
    val type: DiscountType,
    val value: Long,
    val maxDiscount: Long? = null,
    val minOrderValue: Long = 0,
    val startDate: String,
    val endDate: String,
    val usageLimit: Int,
    val usedCount: Int = 0,
    val active: Boolean = true
) {
    val remaining: Int
        get() = usageLimit - usedCount

    fun discountFor(subtotal: Long): Long {
        var discount = if (type == DiscountType.FIXED) value else subtotal * value / 100
        if (maxDiscount != null && discount > maxDiscount) discount = maxDiscount
        return discount.coerceAtMost(subtotal)
    }

    val description: String
        get() = if (type == DiscountType.FIXED) "Giảm ${value / 1000}k" else "Giảm $value%"
}
