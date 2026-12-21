package com.example.e_commerceapp.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun todayDisplay(): String = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())

fun monthOf(displayDate: String): String = displayDate.substringAfter("/")
