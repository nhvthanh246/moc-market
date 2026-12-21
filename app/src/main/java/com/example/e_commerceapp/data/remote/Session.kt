package com.example.e_commerceapp.data.remote

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Session(context: Context?) {
    private val prefs = context?.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val mutableToken = MutableStateFlow(prefs?.getString(KEY_TOKEN, null))
    val token: StateFlow<String?> = mutableToken.asStateFlow()

    fun save(token: String) {
        prefs?.edit()?.putString(KEY_TOKEN, token)?.apply()
        mutableToken.value = token
    }

    fun clear() {
        prefs?.edit()?.remove(KEY_TOKEN)?.apply()
        mutableToken.value = null
    }

    val isSignedIn: Boolean
        get() = token.value != null

    private companion object {
        const val KEY_TOKEN = "token"
    }
}
