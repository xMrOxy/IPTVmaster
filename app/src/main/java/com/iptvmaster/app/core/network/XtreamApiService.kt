package com.iptvmaster.app.core.network

import com.iptvmaster.app.core.network.dto.XtreamAuthResponseDto
import com.iptvmaster.app.core.network.dto.XtreamCategoryDto
import com.iptvmaster.app.core.network.dto.XtreamLiveStreamDto
import com.iptvmaster.app.core.network.dto.XtreamSeriesDto
import com.iptvmaster.app.core.network.dto.XtreamSeriesInfoResponseDto
import com.iptvmaster.app.core.network.dto.XtreamShortEpgResponseDto
import com.iptvmaster.app.core.network.dto.XtreamVodInfoResponseDto
import com.iptvmaster.app.core.network.dto.XtreamVodStreamDto
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

interface XtreamApiService {
    @GET
    suspend fun authenticate(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
    ): XtreamAuthResponseDto

    @GET
    suspend fun getCategories(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String,
    ): List<XtreamCategoryDto>

    @GET
    suspend fun getLiveStreams(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_streams",
    ): List<XtreamLiveStreamDto>

    @GET
    suspend fun getVodStreams(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_streams",
    ): List<XtreamVodStreamDto>

    @GET
    suspend fun getSeries(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series",
    ): List<XtreamSeriesDto>

    @GET
    suspend fun getVodInfo(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("vod_id") vodId: Long,
        @Query("action") action: String = "get_vod_info",
    ): XtreamVodInfoResponseDto

    @GET
    suspend fun getSeriesInfo(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("series_id") seriesId: Long,
        @Query("action") action: String = "get_series_info",
    ): XtreamSeriesInfoResponseDto

    @GET
    suspend fun getShortEpg(
        @Url playerApiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("stream_id") streamId: Long,
        @Query("limit") limit: Int = 10,
        @Query("action") action: String = "get_short_epg",
    ): XtreamShortEpgResponseDto

    @Streaming
    @GET
    suspend fun downloadStreaming(@Url url: String): ResponseBody
}
