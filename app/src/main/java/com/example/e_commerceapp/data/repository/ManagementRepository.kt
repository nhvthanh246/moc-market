package com.example.e_commerceapp.data.repository

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.StateFlow

interface ManagementRepository {
    val users: StateFlow<List<UserAccount>>
    val carriers: StateFlow<List<ShippingCarrier>>

    suspend fun setUserLocked(email: String, locked: Boolean)
    suspend fun saveCarrier(carrier: ShippingCarrier)
    suspend fun setCarrierActive(carrierId: String, active: Boolean)
    suspend fun refresh() {}
}
