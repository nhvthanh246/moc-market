package com.example.e_commerceapp.ui.navigation

object AppDestination {
    const val HOME = "home"
    const val CATEGORY = "category"
    const val SEARCH = "search"
    const val CART = "cart"
    const val ORDERS = "orders"
    const val ACCOUNT = "account"
    const val PRODUCT = "product/{id}"
    const val ORDER = "order/{id}"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val PROFILE = "profile"
    const val ADDRESSES = "addresses"
    const val PASSWORD = "password"
    const val SHOP = "shop/{id}"
    const val SELLER = "seller"
    const val ADMIN = "admin"

    val tabs = listOf(HOME, CATEGORY, CART, ORDERS, ACCOUNT)
}
