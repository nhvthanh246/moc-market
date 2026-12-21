package com.example.e_commerceapp.core.util

import java.text.NumberFormat
import java.util.Locale

fun money(value: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"))
    return formatter.format(value)
}
