package com.example.e_commerceapp.data.remote.account

import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.*

fun AddressDto.toAddress(): Address = Address(
    id = id.toString(),
    label = label,
    recipientName = recipientName,
    phone = recipientPhone,
    line = addressLine,
    isDefault = isDefault
)

fun Address.toRequest(): AddressRequest = AddressRequest(
    label = label.trim().ifBlank { "Nhà riêng" },
    recipientName = recipientName.trim(),
    recipientPhone = phone.trim(),
    addressLine = line.trim(),
    isDefault = isDefault
)

fun UserDto.toAccountState(defaultLine: String): AccountState = AccountState(
    profile = Profile(
        name = fullName?.takeIf { it.isNotBlank() } ?: username,
        email = email,
        phone = phone,
        address = defaultLine
    ),
    signedIn = true,
    isAdmin = role == "admin"
)

fun CartDto.toCartItems(absoluteUrl: (String?) -> String?): List<CartItem> =
    shops.flatMap { shop ->
        shop.items.map { item -> item.toCartItem(shop, absoluteUrl) }
    }

private fun CartItemDto.toCartItem(shop: CartShopDto, absoluteUrl: (String?) -> String?): CartItem {
    val variant = Variant(
        id = variantId.toString(),
        label = label.ifBlank { "Mặc định" },
        price = price,
        stock = stockQuantity,
        sku = sku,
        color = color.orEmpty(),
        size = size.orEmpty()
    )
    val product = Product(
        id = productId.toString(),
        name = productName,
        category = categoryName.orEmpty(),
        shop = shop.shopName,
        imageRes = R.drawable.app_logo,
        description = "",
        rating = "",
        variants = listOf(variant),
        categoryId = categoryId?.toString().orEmpty(),
        shopId = shop.shopId.toString(),
        imageUrl = absoluteUrl(imageUrl)
    )
    return CartItem(product, variant, quantity)
}
