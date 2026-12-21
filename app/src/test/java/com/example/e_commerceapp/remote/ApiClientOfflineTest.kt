package com.example.e_commerceapp.remote

import com.example.e_commerceapp.core.util.NetworkException
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.remote.Session
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ApiClientOfflineTest {
    private val client = ApiClient("http://localhost/", Session(null))

    @Test
    fun ioErrorMarksOfflineAndThrowsNetworkException() = runBlocking {
        try {
            client.call<Unit> { throw IOException("mất mạng") }
            fail("Phải báo lỗi")
        } catch (exception: NetworkException) {
            assertTrue(exception.message!!.startsWith("Không kết nối được máy chủ"))
        }
        assertTrue(client.offline.value)
    }

    @Test
    fun successfulCallClearsOffline() = runBlocking {
        runCatching { client.call<Unit> { throw IOException("mất mạng") } }
        assertTrue(client.offline.value)

        assertEquals(42, client.call { 42 })
        assertFalse(client.offline.value)
    }

    @Test
    fun serverErrorIsNotANetworkError() = runBlocking {
        runCatching { client.call<Unit> { throw IOException("mất mạng") } }
        val body = """{"error":{"code":"BUSINESS_RULE","message":"SKU P01-CC chỉ còn 5 sản phẩm"}}"""
        try {
            client.call<Unit> { throw HttpException(Response.error<Unit>(400, body.toResponseBody())) }
            fail("Phải báo lỗi")
        } catch (exception: IllegalStateException) {
            assertFalse(exception is NetworkException)
            assertEquals("SKU P01-CC chỉ còn 5 sản phẩm", exception.message)
        }
        assertFalse(client.offline.value)
    }
}
