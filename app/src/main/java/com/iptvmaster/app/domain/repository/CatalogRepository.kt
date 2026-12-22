package com.iptvmaster.app.domain.repository

import androidx.paging.PagingData
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.Episode
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.SeriesItem
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.model.VodItem
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    val syncState: Flow<SyncState>

    suspend fun syncProfile(profileId: Long): AppResult<Unit>

    suspend fun syncSection(profileId: Long, mediaType: MediaType): AppResult<Unit>

    fun observeCategories(profileId: Long, type: MediaType): Flow<List<Category>>

    fun observeChannelsPaged(profileId: Long, categoryId: String?): Flow<PagingData<Channel>>
    fun observeChannelsByCategory(profileId: Long, categoryId: String?): Flow<List<Channel>>
    fun observeTopChannels(profileId: Long, limit: Int = 20): Flow<List<Channel>>
    fun observeFavoriteChannels(profileId: Long): Flow<List<Channel>>
    suspend fun getChannelById(profileId: Long, channelId: Long): Channel?
    fun searchChannels(profileId: Long, query: String, limit: Int = 50): Flow<List<Channel>>

    fun observeVodsPaged(profileId: Long, categoryId: String?): Flow<PagingData<VodItem>>
    fun observeTopVods(profileId: Long, limit: Int = 20): Flow<List<VodItem>>
    suspend fun getVodDetail(profileId: Long, vodId: Long, forceRefresh: Boolean = false): AppResult<VodItem>
    fun searchVods(profileId: Long, query: String, limit: Int = 50): Flow<List<VodItem>>

    fun observeSeriesPaged(profileId: Long, categoryId: String?): Flow<PagingData<SeriesItem>>
    fun observeTopSeries(profileId: Long, limit: Int = 20): Flow<List<SeriesItem>>
    suspend fun getSeriesDetail(
        profileId: Long,
        seriesId: Long,
        forceRefresh: Boolean = false,
    ): AppResult<Pair<SeriesItem, List<Episode>>>
    fun observeEpisodes(profileId: Long, seriesId: Long): Flow<List<Episode>>
    suspend fun getEpisodeById(profileId: Long, episodeId: Long): Episode?
    fun searchSeries(profileId: Long, query: String, limit: Int = 50): Flow<List<SeriesItem>>
}
