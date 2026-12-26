package com.example.e_commerceapp.data.remote.order

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface OrderApi {
    @GET("orders")
    suspend fun myOrders(@Query("page") page: Int, @Query("size") size: Int): List<OrderDto>

    @GET("seller/orders")
    suspend fun shopOrders(@Query("page") page: Int, @Query("size") size: Int): List<OrderDto>

    @GET("admin/orders")
    suspend fun allOrders(@Query("page") page: Int, @Query("size") size: Int): List<OrderDto>

    @GET("reviews")
    suspend fun reviews(@Query("productIds") productIds: String?): List<ReviewDto>

    @POST("orders/checkout")
    suspend fun checkout(@Body body: CheckoutBody): CheckoutResponseDto

    @POST("orders/{id}/pay")
    suspend fun pay(@Path("id") id: Long): OrderDto

    @POST("orders/{id}/cancel")
    suspend fun cancel(@Path("id") id: Long, @Body body: ReasonBody): OrderDto

    @POST("orders/{id}/complete")
    suspend fun complete(@Path("id") id: Long): OrderDto

    @POST("orders/{id}/items/{variantId}/rating")
    suspend fun rate(@Path("id") id: Long, @Path("variantId") variantId: Long, @Body body: RatingBody)

    @POST("orders/{id}/items/{variantId}/reviews")
    suspend fun addReview(@Path("id") id: Long, @Path("variantId") variantId: Long, @Body body: CommentBody)

    @POST("seller/orders/{id}/confirm")
    suspend fun confirm(@Path("id") id: Long): OrderDto

    @POST("seller/orders/{id}/reject")
    suspend fun reject(@Path("id") id: Long, @Body body: ReasonBody): OrderDto

    @POST("seller/orders/{id}/ship")
    suspend fun ship(@Path("id") id: Long, @Body body: ShipBody): OrderDto

    @POST("seller/orders/{id}/deliver")
    suspend fun deliver(@Path("id") id: Long): OrderDto

    @POST("seller/orders/{id}/fail")
    suspend fun fail(@Path("id") id: Long): OrderDto
}

interface ManagementApi {
    @GET("admin/users")
    suspend fun users(@Query("page") page: Int, @Query("size") size: Int): AdminUserPageDto

    @POST("admin/users/{id}/lock")
    suspend fun lock(@Path("id") id: Long): AdminUserDto

    @POST("admin/users/{id}/unlock")
    suspend fun unlock(@Path("id") id: Long): AdminUserDto

    @GET("carriers")
    suspend fun activeCarriers(): List<CarrierDto>

    @GET("admin/carriers")
    suspend fun allCarriers(): List<CarrierDto>

    @POST("admin/carriers")
    suspend fun createCarrier(@Body body: CarrierBody): CarrierDto

    @PUT("admin/carriers/{id}")
    suspend fun updateCarrier(@Path("id") id: Long, @Body body: CarrierBody): CarrierDto
}
