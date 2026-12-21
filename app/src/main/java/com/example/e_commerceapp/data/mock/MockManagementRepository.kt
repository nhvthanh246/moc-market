package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.flow.asStateFlow

class MockManagementRepository(private val store: MockStore) : ManagementRepository {
    override val users = store.users.asStateFlow()
    override val carriers = store.carriers.asStateFlow()

    override suspend fun setUserLocked(email: String, locked: Boolean) {
        val user = store.users.value.find { item -> item.email == email }
        checkNotNull(user) { "Không tìm thấy tài khoản." }
        check(!user.isAdmin) { "Không thể khóa tài khoản quản trị." }
        store.users.value = store.users.value.map { item -> if (item.email == email) item.copy(locked = locked) else item }
        if (locked && store.currentEmail.equals(email, ignoreCase = true)) {
            store.account.value = store.account.value.copy(signedIn = false, isAdmin = false)
        }
    }

    override suspend fun saveCarrier(carrier: ShippingCarrier) {
        check(carrier.name.isNotBlank()) { "Vui lòng nhập tên đơn vị vận chuyển." }
        check(store.carriers.value.none { item -> item.name.equals(carrier.name.trim(), ignoreCase = true) && item.id != carrier.id }) {
            "Đơn vị vận chuyển đã tồn tại."
        }
        val saved = carrier.copy(name = carrier.name.trim())
        store.carriers.value = if (carrier.id.isBlank()) {
            store.carriers.value + saved.copy(id = store.newId("carrier"))
        } else {
            store.carriers.value.map { item -> if (item.id == carrier.id) saved else item }
        }
    }

    override suspend fun setCarrierActive(carrierId: String, active: Boolean) {
        store.carriers.value = store.carriers.value.map { item ->
            if (item.id == carrierId) item.copy(active = active) else item
        }
    }
}
