package com.example.e_commerceapp.data.repository

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.StateFlow

interface AccountRepository {
    val account: StateFlow<AccountState>
    val addresses: StateFlow<List<Address>>

    suspend fun login(email: String, password: String)
    suspend fun register(name: String, email: String, phone: String, password: String)
    suspend fun logout()
    suspend fun updateProfile(profile: Profile)
    suspend fun refresh() {}
    suspend fun changePassword(currentPassword: String, newPassword: String)

    suspend fun saveAddress(address: Address)
    suspend fun deleteAddress(addressId: String)
    suspend fun setDefaultAddress(addressId: String)
}
