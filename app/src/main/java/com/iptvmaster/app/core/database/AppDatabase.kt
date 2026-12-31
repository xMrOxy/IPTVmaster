package com.iptvmaster.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
    exportSchema = true,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN lastLiveSyncAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE profiles ADD COLUMN lastVodSyncAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE profiles ADD COLUMN lastSeriesSyncAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE profiles SET lastLiveSyncAtMs = lastSyncAtMs, " +
                        "lastVodSyncAtMs = lastSyncAtMs, " +
                        "lastSeriesSyncAtMs = lastSyncAtMs",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN lastEpgSyncAtMs INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
