package com.iptvmaster.app.di

import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.NetworkClientFactory
import com.iptvmaster.app.core.network.TmdbApiService
import com.iptvmaster.app.core.network.XtreamApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = NetworkClientFactory.createJson()

    @Provides
    @Singleton
    fun provideOkHttpClient(
        userPreferencesDataStore: UserPreferencesDataStore,
    ): OkHttpClient =
        NetworkClientFactory.createOkHttpClient(
            userAgent = "IPTVmaster/${BuildConfig.VERSION_NAME}",
            timeoutSecondsProvider = userPreferencesDataStore::currentHttpTimeoutSeconds,
        )

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = NetworkClientFactory.createRetrofit(
        okHttpClient = okHttpClient,
        json = json,
    )

    @Provides
    @Singleton
    fun provideXtreamApiService(retrofit: Retrofit): XtreamApiService =
        retrofit.create(XtreamApiService::class.java)

    @Provides
    @Singleton
    fun provideTmdbApiService(
        okHttpClient: OkHttpClient,
        json: Json,
    ): TmdbApiService = NetworkClientFactory.createRetrofit(
        okHttpClient = okHttpClient,
        json = json,
        baseUrl = "https://api.themoviedb.org/3/",
    ).create(TmdbApiService::class.java)
}
