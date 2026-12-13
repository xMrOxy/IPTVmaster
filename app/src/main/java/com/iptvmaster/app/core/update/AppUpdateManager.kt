package com.iptvmaster.app.core.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class AppUpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long = 0L,
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data class Available(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(val info: AppUpdateInfo, val progress: Float) : AppUpdateState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String, val isManual: Boolean) : AppUpdateState
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

@Singleton
class AppUpdateManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val preferences: UserPreferencesDataStore,
    private val dispatchers: DispatcherProvider,
    private val latestReleaseUrl: String,
    private val currentVersionName: String,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient,
        json: Json,
        preferences: UserPreferencesDataStore,
        dispatchers: DispatcherProvider,
    ) : this(
        context = context,
        okHttpClient = okHttpClient,
        json = json,
        preferences = preferences,
        dispatchers = dispatchers,
        latestReleaseUrl = DEFAULT_LATEST_RELEASE_URL,
        currentVersionName = BuildConfig.VERSION_NAME,
    )

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    suspend fun checkForUpdates(manual: Boolean) {
        if (_state.value is AppUpdateState.Downloading) return
        if (manual) {
            _state.value = AppUpdateState.Checking
        }

        try {
            val info = withContext(dispatchers.io) { fetchLatestRelease() }
            if (info == null || !isNewerVersion(info.versionName, currentVersionName)) {
                _state.value = if (manual) AppUpdateState.UpToDate else AppUpdateState.Idle
                return
            }

            if (!manual) {
                val skipped = preferences.skippedUpdateVersion.first()
                if (skipped != null && normalizeVersion(skipped) == normalizeVersion(info.versionName)) {
                    _state.value = AppUpdateState.Idle
                    return
                }
            }

            _state.value = AppUpdateState.Available(info)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _state.value = if (manual) {
                AppUpdateState.Error(t.message ?: "Update check failed", isManual = true)
            } else {
                AppUpdateState.Idle
            }
        }
    }

    suspend fun downloadUpdate(info: AppUpdateInfo) {
        if (_state.value is AppUpdateState.Downloading) return
        _state.value = AppUpdateState.Downloading(info, 0f)

        try {
            val apkFile = withContext(dispatchers.io) {
                val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
                updatesDir.listFiles()?.forEach { it.delete() }

                val safeVersion = info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val targetFile = File(updatesDir, "IPTVmaster-$safeVersion.apk")

                val request = Request.Builder()
                    .url(info.apkDownloadUrl)
                    .get()
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("HTTP ${response.code} downloading APK")
                    }
                    val body = response.body ?: error("Empty APK response")
                    val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                    var downloaded = 0L
                    var lastEmittedPct = -1

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                    if (pct != lastEmittedPct) {
                                        lastEmittedPct = pct
                                        _state.value = AppUpdateState.Downloading(info, pct / 100f)
                                    }
                                }
                            }
                        }
                    }
                    if (downloaded <= 0L) {
                        targetFile.delete()
                        error("Downloaded APK is empty")
                    }
                }
                targetFile
            }
            _state.value = AppUpdateState.ReadyToInstall(info, apkFile)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _state.value = AppUpdateState.Error(t.message ?: "Download failed", isManual = true)
        }
    }

    suspend fun skipVersion(versionName: String) {
        preferences.setSkippedUpdateVersion(normalizeVersion(versionName))
        _state.value = AppUpdateState.Idle
    }

    fun dismiss() {
        if (_state.value !is AppUpdateState.Downloading) {
            _state.value = AppUpdateState.Idle
        }
    }

    suspend fun clearDownloadedApks() {
        if (_state.value is AppUpdateState.Downloading) return
        withContext(dispatchers.io) {
            File(context.cacheDir, UPDATES_DIR).listFiles()?.forEach { it.delete() }
        }
    }

    private fun fetchLatestRelease(): AppUpdateInfo? {
        val request = Request.Builder()
            .url(latestReleaseUrl)
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} checking latest release")
            }
            val raw = response.body?.string().orEmpty()
            val dto = json.decodeFromString<GitHubReleaseDto>(raw)
            if (dto.draft || dto.prerelease) return null

            val apkAsset = dto.assets.firstOrNull {
                it.name.equals(PREFERRED_APK_NAME, ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
            } ?: dto.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
            } ?: return null

            val normalizedTag = normalizeVersion(dto.tagName)
            if (normalizedTag.isEmpty()) return null

            return AppUpdateInfo(
                versionName = normalizedTag,
                releaseNotes = dto.body?.trim().orEmpty(),
                apkDownloadUrl = apkAsset.browserDownloadUrl,
                apkSizeBytes = apkAsset.size,
            )
        }
    }

    companion object {
        private const val DEFAULT_LATEST_RELEASE_URL =
            "https://api.github.com/repos/xMrOxy/IPTVmaster/releases/latest"
        private const val PREFERRED_APK_NAME = "IPTVmaster.apk"
        private const val UPDATES_DIR = "updates"

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+').trim()

        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            val remoteParts = normalizeVersion(remoteVersion).split('.').mapNotNull { it.toIntOrNull() }
            val currentParts = normalizeVersion(currentVersion).split('.').mapNotNull { it.toIntOrNull() }
            if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }

        fun createInstallIntent(context: Context, apkFile: File): Intent {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}
