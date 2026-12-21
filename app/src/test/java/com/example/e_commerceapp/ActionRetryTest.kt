package com.example.e_commerceapp

import com.example.e_commerceapp.core.util.NetworkException
import com.example.e_commerceapp.ui.common.ActionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActionRetryTest {
    private class FakeViewModel(private val failures: MutableList<Exception>) : ActionViewModel() {
        var attempts = 0
        var succeeded = 0

        fun save() = runAction {
            attempts++
            if (failures.isNotEmpty()) throw failures.removeAt(0)
            succeeded++
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun networkErrorCanBeRetried() {
        val viewModel = FakeViewModel(mutableListOf(NetworkException("Không kết nối được máy chủ.")))
        viewModel.save()
        assertTrue(viewModel.action.value.canRetry)
        assertEquals("Không kết nối được máy chủ.", viewModel.action.value.error)

        viewModel.retry()
        assertEquals(2, viewModel.attempts)
        assertEquals(1, viewModel.succeeded)
        assertNull(viewModel.action.value.error)
        assertFalse(viewModel.action.value.canRetry)
    }

    @Test
    fun retryStillWorksAfterDialogIsClosed() {
        val viewModel = FakeViewModel(mutableListOf(NetworkException("Mất mạng")))
        viewModel.save()
        viewModel.clearError()
        viewModel.retry()
        assertEquals(1, viewModel.succeeded)
    }

    @Test
    fun businessErrorCannotBeRetried() {
        val viewModel = FakeViewModel(mutableListOf(IllegalStateException("SKU P01-CC chỉ còn 5 sản phẩm")))
        viewModel.save()
        assertFalse(viewModel.action.value.canRetry)
        assertEquals("SKU P01-CC chỉ còn 5 sản phẩm", viewModel.action.value.error)

        viewModel.retry()
        assertEquals(1, viewModel.attempts)
    }

    @Test
    fun retryRunsOnlyOnce() {
        val viewModel = FakeViewModel(mutableListOf(NetworkException("Mất mạng")))
        viewModel.save()
        viewModel.retry()
        viewModel.retry()
        assertEquals(2, viewModel.attempts)
    }
}
