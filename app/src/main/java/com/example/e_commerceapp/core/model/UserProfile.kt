package com.example.e_commerceapp.core.model

data class Profile(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = ""
)

data class AccountState(
    val profile: Profile = Profile(),
    val signedIn: Boolean = false,
    val isAdmin: Boolean = false
)
