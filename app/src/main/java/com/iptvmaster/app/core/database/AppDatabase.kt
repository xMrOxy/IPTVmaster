package com.iptvmaster.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.iptvmaster.app.core.database.dao.CategoryDao
import com.iptvmaster.app.core.database.dao.ChannelDao
import com.iptvmaster.app.core.database.dao.EpgDao
import com.iptvmaster.app.core.database.dao.EpisodeDao
import com.iptvmaster.app.core.database.dao.FavoriteDao
import com.iptvmaster.app.core.database.dao.ProfileDao
import com.iptvmaster.app.core.database.dao.SeriesDao
import com.iptvmaster.app.core.database.dao.VodDao
import com.iptvmaster.app.core.database.dao.WatchHistoryDao
import com.iptvmaster.app.core.database.entity.CategoryEntity
import com.iptvmaster.app.core.database.entity.ChannelEntity
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import com.iptvmaster.app.core.database.entity.EpisodeEntity
import com.iptvmaster.app.core.database.entity.FavoriteEntity
import com.iptvmaster.app.core.database.entity.ProfileEntity
import com.iptvmaster.app.core.database.entity.SeriesEntity
import com.iptvmaster.app.core.database.entity.VodEntity
import com.iptvmaster.app.core.database.entity.WatchHistoryEntity

@Database(
    entities = [
        ProfileEntity::class,
        CategoryEntity::class,
        ChannelEntity::class,
        VodEntity::class,
        SeriesEntity::class,
        EpisodeEntity::class,
        EpgProgramEntity::class,
        FavoriteEntity::class,
        WatchHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun categoryDao(): CategoryDao
    abstract fun channelDao(): ChannelDao
    abstract fun vodDao(): VodDao
    abstract fun seriesDao(): SeriesDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun epgDao(): EpgDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao

    companion object {
        const val DATABASE_NAME = "iptvmaster.db"
    }
}
