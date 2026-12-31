package com.iptvmaster.app.core.update

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.NetworkClientFactory
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateManagerTest {

    private lateinit var context: Context
    private lateinit var server: MockWebServer
    private lateinit var prefsFile: File
    private lateinit var prefs: UserPreferencesDataStore

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        server = MockWebServer().apply { start() }
        prefsFile = File.createTempFile("update_test_prefs", ".preferences_pb", context.cacheDir)
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        prefs = UserPreferencesDataStore(dataStore)
    }

    @After
    fun tearDown() {
        server.shutdown()
        prefsFile.delete()
        File(context.cacheDir, "updates").deleteRecursively()
    }

    @Test
    fun `isNewerVersion compares semantic versions accurately`() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.3.5", "1.3.4"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.3.10", "1.3.4"))
        assertTrue(AppUpdateManager.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.3.4", "1.3.4"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.3.3", "1.3.4"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.3.4-beta1", "1.3.4"))
    }

    @Test
    fun `autoUpdateCheckEnabled defaults to false`() = runTest {
        assertFalse(prefs.autoUpdateCheckEnabled.first())
    }

    @Test
    fun `startup check respects skipped version while manual check still surfaces it`() = runTest {
        val apkUrl = server.url("/download/IPTVmaster.apk").toString()
        val releaseJson = """
            {
              "tag_name": "v1.4.0",
              "body": "New features and fixes",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "IPTVmaster.apk",
                  "size": 1024,
                  "browser_download_url": "$apkUrl"
                }
              ]
            }
        """.trimIndent()

        val manager = AppUpdateManager(
            context = context,
            okHttpClient = NetworkClientFactory.createOkHttpClient(),
            json = NetworkClientFactory.createJson(),
            preferences = prefs,
            dispatchers = testDispatchers,
            latestReleaseUrl = server.url("/releases/latest").toString(),
            currentVersionName = "1.3.4",
        )

        // 1. Auto check finds v1.4.0
        server.enqueue(MockResponse().setBody(releaseJson))
        manager.checkForUpdates(manual = false)
        val available = manager.state.value as AppUpdateState.Available
        assertEquals("1.4.0", available.info.versionName)
        assertEquals(apkUrl, available.info.apkDownloadUrl)

        // 2. Skip v1.4.0 -> next auto check stays Idle
        manager.skipVersion("1.4.0")
        assertEquals(AppUpdateState.Idle, manager.state.value)
        server.enqueue(MockResponse().setBody(releaseJson))
        manager.checkForUpdates(manual = false)
        assertEquals(AppUpdateState.Idle, manager.state.value)

        // 3. Manual check ignores skipped version and surfaces Available again
        server.enqueue(MockResponse().setBody(releaseJson))
        manager.checkForUpdates(manual = true)
        assertTrue(manager.state.value is AppUpdateState.Available)
    }

    @Test
    fun `downloadUpdate writes APK to updates cache dir and removes previous APKs`() = runTest {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val staleApk = File(updatesDir, "IPTVmaster-1.3.0.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val fakeApkBytes = "PK\u0003\u0004fake-apk-payload".toByteArray()
        val expectedSha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(fakeApkBytes)
            .joinToString("") { "%02x".format(it) }
        server.enqueue(MockResponse().setBody(okio.Buffer().write(fakeApkBytes)))

        val manager = AppUpdateManager(
            context = context,
            okHttpClient = NetworkClientFactory.createOkHttpClient(),
            json = NetworkClientFactory.createJson(),
            preferences = prefs,
            dispatchers = testDispatchers,
            latestReleaseUrl = server.url("/releases/latest").toString(),
            currentVersionName = "1.3.4",
            validateDownloadUrl = { true },
            verifyApkSignature = { true },
        )

        val info = AppUpdateInfo(
            versionName = "1.4.0",
            releaseNotes = "Notes",
            apkDownloadUrl = server.url("/download/IPTVmaster.apk").toString(),
            apkSizeBytes = fakeApkBytes.size.toLong(),
            apkSha256 = expectedSha,
        )
        manager.downloadUpdate(info)

        val ready = manager.state.value as AppUpdateState.ReadyToInstall
        assertFalse(staleApk.exists())
        assertTrue(ready.apkFile.exists())
        assertArrayEquals(fakeApkBytes, ready.apkFile.readBytes())

        manager.clearDownloadedApks()
        assertFalse(ready.apkFile.exists())
    }

    @Test
    fun `isTrustedDownloadUrl enforces HTTPS and GitHub domains`() {
        assertTrue(AppUpdateManager.isTrustedDownloadUrl("https://github.com/xMrOxy/IPTVmaster/releases/download/v1.7.2/IPTVmaster.apk"))
        assertTrue(AppUpdateManager.isTrustedDownloadUrl("https://objects.githubusercontent.com/some/asset.apk"))
        assertFalse(AppUpdateManager.isTrustedDownloadUrl("http://github.com/xMrOxy/IPTVmaster/releases/download/v1.7.2/IPTVmaster.apk"))
        assertFalse(AppUpdateManager.isTrustedDownloadUrl("https://evil-github.com/IPTVmaster.apk"))
        assertFalse(AppUpdateManager.isTrustedDownloadUrl("https://github.com.evil.example/IPTVmaster.apk"))
    }

    @Test
    fun `downloadUpdate rejects untrusted URL and checksum mismatch and deletes bad APK`() = runTest {
        val strictManager = AppUpdateManager(
            context = context,
            okHttpClient = NetworkClientFactory.createOkHttpClient(),
            json = NetworkClientFactory.createJson(),
            preferences = prefs,
            dispatchers = testDispatchers,
            latestReleaseUrl = server.url("/releases/latest").toString(),
            currentVersionName = "1.3.4",
        )
        strictManager.downloadUpdate(
            AppUpdateInfo(
                versionName = "1.4.0",
                releaseNotes = "",
                apkDownloadUrl = "http://evil.example/fake.apk",
            ),
        )
        assertTrue(strictManager.state.value is AppUpdateState.Error)

        val fakeApkBytes = "corrupt-payload".toByteArray()
        server.enqueue(MockResponse().setBody(okio.Buffer().write(fakeApkBytes)))
        val hookedManager = AppUpdateManager(
            context = context,
            okHttpClient = NetworkClientFactory.createOkHttpClient(),
            json = NetworkClientFactory.createJson(),
            preferences = prefs,
            dispatchers = testDispatchers,
            latestReleaseUrl = server.url("/releases/latest").toString(),
            currentVersionName = "1.3.4",
            validateDownloadUrl = { true },
            verifyApkSignature = { true },
        )
        hookedManager.downloadUpdate(
            AppUpdateInfo(
                versionName = "1.4.0",
                releaseNotes = "",
                apkDownloadUrl = server.url("/download/bad.apk").toString(),
                apkSha256 = "0".repeat(64),
            ),
        )
        assertTrue(hookedManager.state.value is AppUpdateState.Error)
        assertTrue(File(context.cacheDir, "updates").listFiles().orEmpty().isEmpty())
    }
}
