package com.iptvmaster.app.core.network

import java.util.concurrent.TimeUnit
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object NetworkClientFactory {
    const val PLACEHOLDER_BASE_URL = "https://localhost/"
    const val DEFAULT_USER_AGENT = "IPTVmaster/1.0"

    @OptIn(ExperimentalSerializationApi::class)
    fun createJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun createOkHttpClient(
        userAgent: String = DEFAULT_USER_AGENT,
        connectTimeoutSeconds: Long = 30L,
        readTimeoutSeconds: Long = 120L,
        writeTimeoutSeconds: Long = 30L,
        timeoutSecondsProvider: (() -> Int)? = null,
    ): OkHttpClient {
        val userAgentInterceptor = Interceptor { chain ->
            val original = chain.request()
            val request = if (original.header("User-Agent") == null) {
                original.newBuilder()
                    .header("User-Agent", userAgent)
                    .build()
            } else {
                original
            }
            chain.proceed(request)
        }

        val builder = OkHttpClient.Builder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor(userAgentInterceptor)

        if (timeoutSecondsProvider != null) {
            builder.addInterceptor { chain ->
                val timeoutSec = timeoutSecondsProvider().coerceIn(5, 120)
                chain
                    .withConnectTimeout(timeoutSec, TimeUnit.SECONDS)
                    .withReadTimeout(timeoutSec, TimeUnit.SECONDS)
                    .proceed(chain.request())
            }
        }

        return builder.build()
    }

    fun createRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
        baseUrl: String = PLACEHOLDER_BASE_URL,
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }
}
