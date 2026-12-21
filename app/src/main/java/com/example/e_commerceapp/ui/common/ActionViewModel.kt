package com.example.e_commerceapp.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.e_commerceapp.core.util.NetworkException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActionState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val canRetry: Boolean = false
)

open class ActionViewModel : ViewModel() {
    private val mutableAction = MutableStateFlow(ActionState())
    val action = mutableAction.asStateFlow()

    private var failedBlock: (suspend () -> Unit)? = null

    protected fun runAction(block: suspend () -> Unit) {
        if (mutableAction.value.isLoading) return
        viewModelScope.launch {
            mutableAction.value = ActionState(isLoading = true)
            try {
                block()
                failedBlock = null
                mutableAction.value = ActionState()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                val network = exception is NetworkException
                failedBlock = if (network) block else null
                mutableAction.value = ActionState(
                    error = exception.message ?: "Có lỗi xảy ra. Vui lòng thử lại.",
                    canRetry = network
                )
            }
        }
    }

    fun retry() {
        val block = failedBlock ?: return
        failedBlock = null
        mutableAction.value = ActionState()
        runAction(block)
    }

    fun clearError() {
        mutableAction.value = mutableAction.value.copy(error = null, canRetry = false)
    }
}
