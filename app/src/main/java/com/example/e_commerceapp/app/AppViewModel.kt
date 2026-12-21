package com.example.e_commerceapp.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    val container = AppContainer.create(application)

    private val mutableRetrying = MutableStateFlow(false)
    val retrying: StateFlow<Boolean> = mutableRetrying.asStateFlow()

    fun retryConnection() {
        if (mutableRetrying.value) return
        viewModelScope.launch {
            mutableRetrying.value = true
            try {
                container.refreshAll()
            } finally {
                mutableRetrying.value = false
            }
        }
    }
}
