package com.example.e_commerceapp.data.remote.order

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ApiManagementRepository(private val client: ApiClient, private val scope: CoroutineScope) : ManagementRepository {
    private val api = client.create<ManagementApi>()
    private val mutableUsers = MutableStateFlow<List<UserAccount>>(emptyList())
    private val mutableCarriers = MutableStateFlow<List<ShippingCarrier>>(emptyList())

    override val users: StateFlow<List<UserAccount>> = mutableUsers.asStateFlow()
    override val carriers: StateFlow<List<ShippingCarrier>> = mutableCarriers.asStateFlow()

    private var userIds: Map<String, Long> = emptyMap()

    init {
        scope.launch {
            client.session.token.collectLatest { ignoreErrors { refresh() } }
        }
    }

    override suspend fun refresh() {
        val signedIn = client.session.token.value != null
        val adminUsers = if (signedIn) {
            client.call { nullIfForbidden { loadAllPages { page, size -> api.users(page, size).items } } }
        } else {
            null
        }
        userIds = adminUsers.orEmpty().associate { user -> user.email.lowercase() to user.id }
        mutableUsers.value = adminUsers.orEmpty().map { user -> user.toUserAccount() }

        val carrierList = if (adminUsers != null) {
            client.call { api.allCarriers() }
        } else {
            client.call { api.activeCarriers() }
        }
        mutableCarriers.value = carrierList.map { carrier -> carrier.toCarrier() }
    }

    private suspend fun reload() = ignoreErrors { refresh() }

    override suspend fun setUserLocked(email: String, locked: Boolean) {
        val id = userIds[email.lowercase()] ?: throw IllegalStateException("Không tìm thấy tài khoản.")
        client.call { if (locked) api.lock(id) else api.unlock(id) }
        reload()
    }

    override suspend fun saveCarrier(carrier: ShippingCarrier) {
        val body = CarrierBody(carrier.name.trim(), carrier.active)
        if (carrier.id.isBlank()) {
            client.call { api.createCarrier(body) }
        } else {
            client.call { api.updateCarrier(carrierNumber(carrier.id), body) }
        }
        reload()
    }

    override suspend fun setCarrierActive(carrierId: String, active: Boolean) {
        val current = carriers.value.find { item -> item.id == carrierId }
            ?: throw IllegalStateException("Không tìm thấy đơn vị vận chuyển.")
        client.call { api.updateCarrier(carrierNumber(carrierId), CarrierBody(current.name, active)) }
        reload()
    }

    private fun carrierNumber(carrierId: String): Long =
        carrierId.toLongOrNull() ?: throw IllegalStateException("Không tìm thấy đơn vị vận chuyển.")
}
