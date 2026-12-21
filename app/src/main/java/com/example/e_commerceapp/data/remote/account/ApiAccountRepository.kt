package com.example.e_commerceapp.data.remote.account

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ApiAccountRepository(private val client: ApiClient, private val scope: CoroutineScope) : AccountRepository {
    private val api = client.create<AccountApi>()

    private val signedOut = AccountState(profile = Profile(name = "", email = "", phone = "", address = ""))

    private val mutableAccount = MutableStateFlow(signedOut)
    private val mutableAddresses = MutableStateFlow<List<Address>>(emptyList())
    override val account: StateFlow<AccountState> = mutableAccount.asStateFlow()
    override val addresses: StateFlow<List<Address>> = mutableAddresses.asStateFlow()

    private val loadLock = Mutex()

    init {
        scope.launch {
            client.session.token.collectLatest { token ->
                if (token == null) {
                    clearLocal()
                } else {
                    try {
                        load(token)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (ignored: Exception) {
                    }
                }
            }
        }
    }

    override suspend fun login(email: String, password: String) {
        val response = client.call { api.login(LoginRequest(email.trim(), password)) }
        client.session.save(response.token)
        load(response.token)
    }

    override suspend fun register(name: String, email: String, phone: String, password: String) {
        check(name.isNotBlank()) { "Vui lòng nhập họ tên." }
        val cleanEmail = email.trim()
        val cleanPhone = phone.trim()
        val username = usernameFrom(cleanEmail)
        val response = try {
            client.call { api.register(RegisterRequest(username, cleanEmail, cleanPhone, password, name.trim())) }
        } catch (exception: IllegalStateException) {
            if (exception.message?.contains("Tên đăng nhập") != true) throw exception
            val retryName = (username.take(MAX_USERNAME - 5) + "_" + cleanPhone.takeLast(4))
            client.call { api.register(RegisterRequest(retryName, cleanEmail, cleanPhone, password, name.trim())) }
        }
        client.session.save(response.token)
        load(response.token)
    }

    override suspend fun logout() {
        client.session.clear()
        clearLocal()
    }

    override suspend fun updateProfile(profile: Profile) {
        val user = client.call { api.updateMe(UpdateMeRequest(profile.name.trim(), profile.phone.trim())) }
        mutableAccount.value = user.toAccountState(defaultLine())
    }

    override suspend fun refresh() {
        val token = client.session.token.value
        if (token == null) {
            clearLocal()
        } else {
            load(token)
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String) {
        check(newPassword.length >= 6) { "Mật khẩu mới phải có ít nhất 6 ký tự." }
        client.call { api.changePassword(ChangePasswordRequest(currentPassword, newPassword)) }
    }

    override suspend fun saveAddress(address: Address) {
        check(address.recipientName.isNotBlank() && address.line.isNotBlank()) { "Vui lòng nhập người nhận và địa chỉ." }
        if (address.id.isBlank()) {
            client.call { api.addAddress(address.toRequest()) }
        } else {
            client.call { api.updateAddress(address.id, address.toRequest()) }
        }
        reloadAddresses()
    }

    override suspend fun deleteAddress(addressId: String) {
        client.call { api.deleteAddress(addressId) }
        reloadAddresses()
    }

    override suspend fun setDefaultAddress(addressId: String) {
        client.call { api.setDefaultAddress(addressId) }
        reloadAddresses()
    }

    private suspend fun load(token: String) = loadLock.withLock {
        val user = client.call { api.me() }
        val list = client.call { api.addresses() }.map { dto -> dto.toAddress() }
        if (client.session.token.value != token) return@withLock
        mutableAddresses.value = list
        mutableAccount.value = user.toAccountState(defaultLineOf(list))
    }

    private suspend fun reloadAddresses() = loadLock.withLock {
        val list = client.call { api.addresses() }.map { dto -> dto.toAddress() }
        mutableAddresses.value = list
        val current = mutableAccount.value
        mutableAccount.value = current.copy(profile = current.profile.copy(address = defaultLineOf(list)))
    }

    private fun defaultLine(): String = defaultLineOf(mutableAddresses.value)

    private fun defaultLineOf(list: List<Address>): String =
        list.firstOrNull { address -> address.isDefault }?.line.orEmpty()

    private fun clearLocal() {
        mutableAccount.value = signedOut
        mutableAddresses.value = emptyList()
    }

    private companion object {
        const val MAX_USERNAME = 50

        fun usernameFrom(email: String): String {
            val local = email.substringBefore("@").lowercase()
            val clean = local.map { char -> if (char.isLetterOrDigit() || char == '.' || char == '_') char else '_' }
                .joinToString("")
                .take(MAX_USERNAME)
            return clean.ifBlank { "user" }
        }
    }
}
