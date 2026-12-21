package com.example.e_commerceapp.data.remote

import android.util.Log
import com.example.e_commerceapp.core.util.NetworkException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiClient(baseUrl: String, val session: Session) {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    val baseUrl: String = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val token = session.token.value
            val request = if (token == null) {
                chain.request()
            } else {
                chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            }
            chain.proceed(request)
        }
        .build()

    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(this.baseUrl)
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    inline fun <reified T> create(): T = retrofit.create(T::class.java)

    fun absoluteUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        return baseUrl + path.removePrefix("/")
    }

    private val mutableOffline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = mutableOffline.asStateFlow()

    suspend fun <T> call(block: suspend () -> T): T {
        try {
            val result = block()
            mutableOffline.value = false
            return result
        } catch (exception: HttpException) {
            mutableOffline.value = false
            if (exception.code() == 401) {
                session.clear()
            }
            throw IllegalStateException(errorMessage(exception))
        } catch (exception: IOException) {
            mutableOffline.value = true
            runCatching { Log.w("ApiClient", "Lỗi kết nối tới $baseUrl", exception) }
            throw NetworkException("Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.")
        }
    }

    private fun errorMessage(exception: HttpException): String {
        val body = exception.response()?.errorBody()?.string()
        val message = try {
            body?.let { text ->
                json.parseToJsonElement(text).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            }
        } catch (ignored: Exception) {
            null
        }
        return message ?: "Máy chủ báo lỗi (${exception.code()})."
    }
}
