package com.example.e_commerceapp.data.remote.catalog

import kotlinx.serialization.Serializable

@Serializable
data class MeDto(
    val id: Long,
    val email: String = "",
    val role: String = "customer",
    val shop: MeShopDto? = null
)

@Serializable
data class MeShopDto(val id: Long, val name: String = "", val status: String = "")

@Serializable
data class CategoryDto(
    val id: Long,
    val parentId: Long? = null,
    val name: String,
    val commissionRate: Double = 0.0,
    val children: List<CategoryDto> = emptyList()
)

@Serializable
data class ShopDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val status: String = "active",
    val ownerEmail: String? = null
)

@Serializable
data class VariantDto(
    val id: Long,
    val productId: Long = 0,
    val sku: String = "",
    val color: String? = null,
    val size: String? = null,
    val label: String = "",
    val price: Long,
    val stockQuantity: Int = 0,
    val isActive: Boolean = true
)

@Serializable
data class ProductDto(
    val id: Long,
    val shopId: Long,
    val shopName: String? = null,
    val categoryId: Long,
    val categoryName: String? = null,
    val name: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val status: String = "active",
    val avgRating: Double? = null,
    val ratingCount: Int = 0,
    val variants: List<VariantDto> = emptyList()
)

@Serializable
data class ProductPageDto(
    val items: List<ProductDto> = emptyList(),
    val page: Int = 1,
    val size: Int = 20,
    val total: Int = 0
)

@Serializable
data class VoucherDto(
    val id: Long,
    val code: String,
    val shopId: Long? = null,
    val discountType: String,
    val discountValue: Long,
    val maxDiscount: Long? = null,
    val minOrderValue: Long = 0,
    val startAt: String,
    val endAt: String,
    val usageLimit: Int,
    val usedCount: Int = 0,
    val refundUsageOnCancel: Boolean = true,
    val isActive: Boolean = true
)

@Serializable
data class ValidateVoucherDto(
    val valid: Boolean = false,
    val discount: Long = 0,
    val voucher: VoucherDto
)

@Serializable
data class ShopBody(val name: String, val description: String?)

@Serializable
data class VariantBody(
    val sku: String,
    val color: String?,
    val size: String?,
    val price: Long,
    val stockQuantity: Int,
    val isActive: Boolean
)

@Serializable
data class ProductInfoBody(
    val categoryId: Long,
    val name: String,
    val description: String?,
    val imageUrl: String?
)

@Serializable
data class NewProductBody(
    val categoryId: Long,
    val name: String,
    val description: String?,
    val imageUrl: String?,
    val variants: List<VariantBody>
)

@Serializable
data class CategoryBody(val name: String, val parentId: Long?, val commissionRate: Double)

@Serializable
data class ValidateVoucherBody(val code: String, val shopId: Long, val subtotal: Long)

@Serializable
data class VoucherBody(
    val code: String,
    val discountType: String,
    val discountValue: Long,
    val maxDiscount: Long?,
    val minOrderValue: Long,
    val startAt: String,
    val endAt: String,
    val usageLimit: Int,
    val refundUsageOnCancel: Boolean,
    val isActive: Boolean = true
)
