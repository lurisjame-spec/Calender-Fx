package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val source: String, val fetchedAtMs: Long = System.currentTimeMillis()) : ApiResult<T>()
    data class NotConfigured(val providerName: String, val guide: String) : ApiResult<Nothing>()
    data class Error(val providerName: String, val message: String, val isRateLimited: Boolean = false) : ApiResult<Nothing>()
}

object NetworkClient {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val headerInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .header("User-Agent", "AurumIntelligence-Android/1.0.0 (Macro Terminal)")
            .header("Accept", "application/json, application/xml, text/xml;q=0.9, */*;q=0.8")
            .build()
        chain.proceed(req)
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor(headerInterceptor)
        .build()

    suspend fun <T> executeWithRetry(
        maxAttempts: Int = 2,
        initialDelayMs: Long = 600L,
        block: suspend () -> T
    ): T {
        var lastError: Exception? = null
        var delayMs = initialDelayMs
        repeat(maxAttempts) { attempt ->
            try {
                return block()
            } catch (e: IOException) {
                lastError = e
                if (attempt < maxAttempts - 1) {
                    delay(delayMs)
                    delayMs *= 2
                }
            }
        }
        throw lastError ?: IOException("Request failed after $maxAttempts attempts")
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun extractStatus(response: Response): Pair<Boolean, Boolean> {
        val isRateLimited = response.code == 429
        val isRetryable = response.code in listOf(429, 502, 503, 504)
        return isRateLimited to isRetryable
    }
}
