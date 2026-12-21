package com.example.e_commerceapp.ui.feature.profile

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import com.example.e_commerceapp.ui.common.ActionViewModel

class AccountViewModel(private val repository: AccountRepository) : ActionViewModel() {
    val account = repository.account
    val addresses = repository.addresses

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        runAction {
            repository.login(email, password)
            onSuccess()
        }
    }

    fun register(name: String, email: String, phone: String, password: String, onSuccess: () -> Unit) {
        runAction {
            repository.register(name, email, phone, password)
            onSuccess()
        }
    }

    fun logout() {
        runAction { repository.logout() }
    }

    fun saveProfile(profile: Profile, onSuccess: () -> Unit) {
        runAction {
            repository.updateProfile(profile)
            onSuccess()
        }
    }

    fun refresh() {
        runAction { repository.refresh() }
    }

    fun changePassword(currentPassword: String, newPassword: String, onSuccess: () -> Unit) {
        runAction {
            repository.changePassword(currentPassword, newPassword)
            onSuccess()
        }
    }

    fun saveAddress(address: Address, onSuccess: () -> Unit) {
        runAction {
            repository.saveAddress(address)
            onSuccess()
        }
    }

    fun deleteAddress(addressId: String) {
        runAction { repository.deleteAddress(addressId) }
    }

    fun setDefaultAddress(addressId: String) {
        runAction { repository.setDefaultAddress(addressId) }
    }
}
