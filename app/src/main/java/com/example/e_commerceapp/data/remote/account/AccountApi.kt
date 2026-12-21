package com.example.e_commerceapp.data.remote.account

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface AccountApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest)

    @GET("me")
    suspend fun me(): UserDto

    @PUT("me")
    suspend fun updateMe(@Body body: UpdateMeRequest): UserDto

    @GET("addresses")
    suspend fun addresses(): List<AddressDto>

    @POST("addresses")
    suspend fun addAddress(@Body body: AddressRequest): AddressDto

    @PUT("addresses/{id}")
    suspend fun updateAddress(@Path("id") id: String, @Body body: AddressRequest): AddressDto

    @POST("addresses/{id}/default")
    suspend fun setDefaultAddress(@Path("id") id: String): AddressDto

    @DELETE("addresses/{id}")
    suspend fun deleteAddress(@Path("id") id: String)
}

interface CartApi {
    @GET("cart")
    suspend fun cart(): CartDto

    @PUT("cart/items/{variantId}")
    suspend fun setQuantity(@Path("variantId") variantId: String, @Body body: QuantityRequest)

    @DELETE("cart/items/{variantId}")
    suspend fun removeItem(@Path("variantId") variantId: String)
}
