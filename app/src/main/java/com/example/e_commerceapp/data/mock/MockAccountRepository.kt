package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.flow.asStateFlow

class MockAccountRepository(private val store: MockStore) : AccountRepository {
    override val account = store.account.asStateFlow()
    override val addresses = store.addresses.asStateFlow()

    override suspend fun login(email: String, password: String) {
        val user = store.users.value.find { user -> user.email.equals(email.trim(), ignoreCase = true) }
        checkNotNull(user) { "Email chưa được đăng ký." }
        check(password == store.password) { "Mật khẩu không đúng." }
        check(!user.locked) { "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên." }
        signIn(user)
    }

    override suspend fun register(name: String, email: String, phone: String, password: String) {
        check(name.isNotBlank()) { "Vui lòng nhập họ tên." }
        check(password.length >= 6) { "Mật khẩu cần ít nhất 6 ký tự." }
        check(store.users.value.none { user -> user.email.equals(email.trim(), ignoreCase = true) }) { "Email đã được sử dụng." }
        check(store.users.value.none { user -> user.phone == phone.trim() }) { "Số điện thoại đã được sử dụng." }
        val user = UserAccount(email.trim(), name.trim(), phone.trim())
        store.users.value = store.users.value + user
        signIn(user)
    }

    private fun signIn(user: UserAccount) {
        store.addresses.value = store.addressBooks.getOrPut(user.email.lowercase()) { emptyList() }
        val profile = store.account.value.profile.copy(name = user.name, email = user.email, phone = user.phone, address = defaultAddressLine())
        store.account.value = AccountState(profile = profile, signedIn = true, isAdmin = user.isAdmin)
    }

    override suspend fun logout() {
        store.account.value = AccountState()
        store.addresses.value = emptyList()
    }

    override suspend fun updateProfile(profile: Profile) {
        store.account.value = store.account.value.copy(profile = profile.copy(address = defaultAddressLine()))
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String) {
        check(currentPassword == store.password) { "Mật khẩu hiện tại không đúng." }
        check(newPassword.length >= 6) { "Mật khẩu mới phải có ít nhất 6 ký tự." }
        store.password = newPassword
    }

    override suspend fun saveAddress(address: Address) {
        check(address.line.isNotBlank()) { "Vui lòng nhập địa chỉ." }
        val current = store.addresses.value
        if (address.id.isBlank()) {
            val isFirst = current.isEmpty()
            val newAddress = address.copy(id = store.newId("addr"), isDefault = isFirst || address.isDefault)
            store.addresses.value = current + newAddress
            if (newAddress.isDefault) setDefaultAddress(newAddress.id)
        } else {
            store.addresses.value = current.map { item ->
                if (item.id == address.id) address.copy(isDefault = item.isDefault) else item
            }
            if (address.isDefault) setDefaultAddress(address.id)
        }
        syncDefaultAddress()
    }

    override suspend fun deleteAddress(addressId: String) {
        val removed = store.addresses.value.find { item -> item.id == addressId } ?: return
        val remaining = store.addresses.value.filterNot { item -> item.id == addressId }
        store.addresses.value = if (removed.isDefault && remaining.isNotEmpty()) {
            remaining.mapIndexed { index, item -> item.copy(isDefault = index == 0) }
        } else {
            remaining
        }
        syncDefaultAddress()
    }

    override suspend fun setDefaultAddress(addressId: String) {
        check(store.addresses.value.any { item -> item.id == addressId }) { "Không tìm thấy địa chỉ." }
        store.addresses.value = store.addresses.value.map { item -> item.copy(isDefault = item.id == addressId) }
        syncDefaultAddress()
    }

    private fun defaultAddressLine(): String =
        store.addresses.value.firstOrNull { it.isDefault }?.line.orEmpty()

    private fun syncDefaultAddress() {
        val account = store.account.value
        if (account.signedIn) {
            store.addressBooks[account.profile.email.lowercase()] = store.addresses.value
        }
        store.account.value = account.copy(profile = account.profile.copy(address = defaultAddressLine()))
    }
}
