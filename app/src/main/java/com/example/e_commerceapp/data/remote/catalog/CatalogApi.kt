package com.example.e_commerceapp.data.remote.catalog

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface CatalogApi {
    @GET("me")
    suspend fun me(): MeDto

    @GET("categories")
    suspend fun categories(): List<CategoryDto>

    @GET("shops")
    suspend fun shops(): List<ShopDto>

    @GET("products")
    suspend fun products(@Query("page") page: Int, @Query("size") size: Int): ProductPageDto

    @GET("seller/shop")
    suspend fun sellerShop(): ShopDto

    @POST("seller/shop")
    suspend fun registerShop(@Body body: ShopBody): ShopDto

    @PUT("seller/shop")
    suspend fun updateShop(@Body body: ShopBody): ShopDto

    @GET("seller/products")
    suspend fun sellerProducts(): List<ProductDto>

    @POST("seller/products")
    suspend fun createProduct(@Body body: NewProductBody): ProductDto

    @PUT("seller/products/{id}")
    suspend fun updateProduct(@Path("id") id: Long, @Body body: ProductInfoBody): ProductDto

    @POST("seller/products/{id}/{action}")
    suspend fun changeProductStatus(@Path("id") id: Long, @Path("action") action: String): ProductDto

    @POST("seller/products/{id}/variants")
    suspend fun addVariant(@Path("id") productId: Long, @Body body: VariantBody): VariantDto

    @PUT("seller/variants/{id}")
    suspend fun updateVariant(@Path("id") variantId: Long, @Body body: VariantBody): VariantDto

    @DELETE("seller/variants/{id}")
    suspend fun deleteVariant(@Path("id") variantId: Long)

    @GET("admin/shops")
    suspend fun adminShops(): List<ShopDto>

    @POST("admin/shops/{id}/{action}")
    suspend fun changeShopStatus(@Path("id") shopId: Long, @Path("action") action: String): ShopDto

    @POST("admin/categories")
    suspend fun createCategory(@Body body: CategoryBody): CategoryDto

    @PUT("admin/categories/{id}")
    suspend fun updateCategory(@Path("id") id: Long, @Body body: CategoryBody): CategoryDto

    @GET("vouchers")
    suspend fun vouchers(): List<VoucherDto>

    @POST("vouchers/validate")
    suspend fun validateVoucher(@Body body: ValidateVoucherBody): ValidateVoucherDto

    @GET("seller/vouchers")
    suspend fun sellerVouchers(): List<VoucherDto>

    @POST("seller/vouchers")
    suspend fun createSellerVoucher(@Body body: VoucherBody): VoucherDto

    @PUT("seller/vouchers/{id}")
    suspend fun updateSellerVoucher(@Path("id") id: Long, @Body body: VoucherBody): VoucherDto

    @GET("admin/vouchers")
    suspend fun adminVouchers(): List<VoucherDto>

    @POST("admin/vouchers")
    suspend fun createAdminVoucher(@Body body: VoucherBody): VoucherDto

    @PUT("admin/vouchers/{id}")
    suspend fun updateAdminVoucher(@Path("id") id: Long, @Body body: VoucherBody): VoucherDto
}
