package com.example.e_commerceapp.data.remote.account

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(
    val username: String,
    val email: String,
    val phone: String,
    val password: String,
    val fullName: String
)

@Serializable
data class ChangePasswordRequest(val oldPassword: String, val newPassword: String)

@Serializable
data class UpdateMeRequest(val fullName: String, val phone: String)

@Serializable
data class ShopRefDto(val id: Long, val name: String, val status: String)

@Serializable
data class UserDto(
    val id: Long,
    val username: String,
    val email: String,
    val phone: String,
    val fullName: String? = null,
    val role: String,
    val isSeller: Boolean = false,
    val status: String = "active",
    val shop: ShopRefDto? = null
)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class AddressDto(
    val id: Long,
    val label: String,
    val recipientName: String,
    val recipientPhone: String,
    val addressLine: String,
    val isDefault: Boolean
)

@Serializable
data class AddressRequest(
    val label: String,
    val recipientName: String,
    val recipientPhone: String,
    val addressLine: String,
    val isDefault: Boolean = false
)

@Serializable
data class QuantityRequest(val quantity: Int)

@Serializable
data class CartDto(val shops: List<CartShopDto> = emptyList(), val total: Long = 0)

@Serializable
data class CartShopDto(
    val shopId: Long,
    val shopName: String,
    val items: List<CartItemDto> = emptyList()
)

@Serializable
data class CartItemDto(
    val variantId: Long,
    val productId: Long,
    val productName: String,
    val imageUrl: String? = null,
    val sku: String = "",
    val color: String? = null,
    val size: String? = null,
    val label: String = "",
    val price: Long,
    val quantity: Int,
    val stockQuantity: Int,
    val available: Boolean = true,
    val categoryId: Long? = null,
    val categoryName: String? = null
)
