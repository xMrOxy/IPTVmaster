package com.iptvmaster.app.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrate1To2_copiesLastSyncIntoPerSectionTimestamps() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO profiles (id, name, type, serverUrl, username, password, m3uUrl, xmltvUrl, accountStatus, lastSyncAtMs, createdAtMs) " +
                    "VALUES (1, 'Legacy', 'XTREAM', 'https://example.com', 'u', 'p', '', '', 'Active', 123456, 100)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 2, true, AppDatabase.MIGRATION_1_2)
        migrated.query("SELECT lastLiveSyncAtMs, lastVodSyncAtMs, lastSeriesSyncAtMs FROM profiles WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(123456L, c.getLong(0))
            assertEquals(123456L, c.getLong(1))
            assertEquals(123456L, c.getLong(2))
        }
        migrated.close()
    }

    @Test
    fun migrate2To3_addsLastEpgSyncAtMsWithZeroDefault() {
        helper.createDatabase(TEST_DB, 2).use { db ->
            db.execSQL(
                "INSERT INTO profiles (id, name, type, serverUrl, username, password, m3uUrl, xmltvUrl, accountStatus, lastSyncAtMs, lastLiveSyncAtMs, lastVodSyncAtMs, lastSeriesSyncAtMs, createdAtMs) " +
                    "VALUES (2, 'V2', 'XTREAM', 'https://example.com', 'u', 'p', '', '', 'Active', 999, 999, 999, 999, 200)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 3, true, AppDatabase.MIGRATION_2_3)
        migrated.query("SELECT lastEpgSyncAtMs FROM profiles WHERE id = 2").use { c ->
            c.moveToFirst()
            assertEquals(0L, c.getLong(0))
        }
        migrated.close()
    }

    @Test
    fun migrate1To3_chainsBothMigrationsCleanly() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO profiles (id, name, type, serverUrl, username, password, m3uUrl, xmltvUrl, accountStatus, lastSyncAtMs, createdAtMs) " +
                    "VALUES (3, 'Chain', 'M3U', '', '', '', 'https://example.com/list.m3u', '', 'Active', 777, 300)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            3,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
        )
        migrated.query("SELECT lastLiveSyncAtMs, lastEpgSyncAtMs FROM profiles WHERE id = 3").use { c ->
            c.moveToFirst()
            assertEquals(777L, c.getLong(0))
            assertEquals(0L, c.getLong(1))
        }
        migrated.close()
    }

    companion object {
        private const val TEST_DB = "migration-test.db"
    }
}
