package com.iptvmaster.app.core.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.systemDefaultLocale
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.XtreamUrlBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

data class MediaTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val isSelected: Boolean,
)

data class ExternalSubtitleTrack(
    val id: String,
    val uri: Uri,
    val mimeType: String,
    val language: String?,
    val label: String,
)

data class PlayerNerdStats(
    val resolution: String = "--",
    val fps: String = "--",
    val videoCodec: String = "--",
    val videoBitrate: String = "--",
    val audioCodec: String = "--",
    val audioFormat: String = "--",
    val subtitlesSummary: String = "--",
    val bufferedAheadSec: String = "--",
    val bufferedPercent: Int = 0,
    val droppedFrames: Int = 0,
    val streamHost: String = "--",
    val userAgent: String = "--",
    val bufferPreset: String = "--",
)

data class PlaybackProgress(
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
)

data class PlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val errorMessage: String? = null,
    val videoTracks: List<MediaTrackOption> = emptyList(),
    val isVideoQualityAuto: Boolean = true,
    val audioTracks: List<MediaTrackOption> = emptyList(),
    val subtitleTracks: List<MediaTrackOption> = emptyList(),
    val subtitlesDisabled: Boolean = true,
    val activeExternalSubtitle: ExternalSubtitleTrack? = null,
    val subtitleDiagnostics: List<String> = emptyList(),
    val audioBoostDb: Int = 0,
)

@OptIn(UnstableApi::class)
class IptvPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val userPreferencesDataStore: UserPreferencesDataStore,
) {
    private var exoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var activeUserAgent: String = UserPreferencesDataStore.DEFAULT_USER_AGENT
    private var activeBufferPreset: String = UserPreferencesDataStore.DEFAULT_BUFFER_PRESET
    private var currentStreamUrl: String? = null
    private var activeExternalSubtitle: ExternalSubtitleTrack? = null
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()
    private val _nerdStats = MutableStateFlow(PlayerNerdStats())
    val nerdStats: StateFlow<PlayerNerdStats> = _nerdStats.asStateFlow()

    fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        val (userAgent, timeoutSec, bufferPreset, decoderMode, prefAudio, prefSub, subsEnabled, defaultBoost) =
            userPreferencesDataStore.latestPlayerPrefs
                ?: runBlocking { userPreferencesDataStore.playerPrefsSnapshot.first() }

        val playerClient = okHttpClient.newBuilder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
            .build()
        val httpDataSourceFactory = OkHttpDataSource.Factory(playerClient)
            .setUserAgent(userAgent)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val subtitleParserFactory = IptvSubtitleParserFactory()
        val extractorsFactory = IptvExtractorsFactory(subtitleParserFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context, extractorsFactory)
            .setDataSourceFactory(dataSourceFactory)
            .setSubtitleParserFactory(subtitleParserFactory)

        val (minBuf, maxBuf, playBuf, rebuf) = when (bufferPreset) {
            "fast" -> listOf(5_000, 20_000, 1_000, 2_000)
            "stable" -> listOf(30_000, 90_000, 5_000, 10_000)
            else -> listOf(15_000, 50_000, 2_500, 5_000)
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuf, maxBuf, playBuf, rebuf)
            .build()

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
            val extMode = when (decoderMode) {
                "hardware" -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                "software" -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            }
            setExtensionRendererMode(extMode)
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        _state.update { it.copy(audioBoostDb = defaultBoost) }
        activeUserAgent = userAgent
        activeBufferPreset = bufferPreset

        return ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                volume = 1.0f
                playWhenReady = true
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .apply {
                        if (!prefAudio.isNullOrBlank()) setPreferredAudioLanguage(prefAudio)
                        if (!prefSub.isNullOrBlank()) setPreferredTextLanguage(prefSub)
                        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subsEnabled)
                    }
                    .build()
                addListener(playerListener)
                applyLoudnessEnhancer(audioSessionId, defaultBoost)
                exoPlayer = this
            }
    }

    fun play(
        streamUrl: String,
        resumePositionMs: Long = 0L,
        isLive: Boolean = false,
    ) {
        val effectiveUrl = if (isLive) {
            val preferredFormat = userPreferencesDataStore.latestPlayerPrefs?.preferredLiveFormat
                ?: runBlocking { userPreferencesDataStore.playerPrefsSnapshot.first().preferredLiveFormat }
            XtreamUrlBuilder.applyLiveFormat(streamUrl, preferredFormat)
        } else {
            streamUrl
        }
        currentStreamUrl = effectiveUrl
        activeExternalSubtitle = null
        val player = getOrCreatePlayer()
        val mediaItem = buildMediaItem(effectiveUrl, externalSubtitle = null)

        _progress.value = PlaybackProgress()
        _state.update {
            it.copy(
                isBuffering = true,
                errorMessage = null,
                activeExternalSubtitle = null,
                subtitleDiagnostics = emptyList(),
            )
        }
        player.setMediaItem(mediaItem)
        if (resumePositionMs > 0L) {
            player.seekTo(resumePositionMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun attachExternalSubtitle(
        track: ExternalSubtitleTrack,
    ) {
        val streamUrl = currentStreamUrl ?: return
        val player = exoPlayer ?: return
        val resumePosMs = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady

        activeExternalSubtitle = track
        _state.update {
            it.copy(
                isBuffering = true,
                activeExternalSubtitle = track,
            )
        }

        val builder = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (!track.language.isNullOrBlank()) {
            builder.setPreferredTextLanguage(track.language)
        }
        player.trackSelectionParameters = builder.build()

        player.setMediaItem(buildMediaItem(streamUrl, track), resumePosMs)
        player.prepare()
        player.playWhenReady = wasPlaying
    }

    private fun buildMediaItem(
        streamUrl: String,
        externalSubtitle: ExternalSubtitleTrack?,
    ): MediaItem {
        val mimeType = inferMimeType(streamUrl)
        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(streamUrl))
        if (mimeType != null) {
            mediaItemBuilder.setMimeType(mimeType)
        }
        if (externalSubtitle != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(externalSubtitle.uri)
                .setId(externalSubtitle.id)
                .setMimeType(externalSubtitle.mimeType)
                .setLanguage(externalSubtitle.language)
                .setLabel(externalSubtitle.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
                .build()
            mediaItemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }
        return mediaItemBuilder.build()
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun pause() {
        exoPlayer?.playWhenReady = false
        exoPlayer?.pause()
    }

    fun restartLive(streamUrl: String) {
        exoPlayer?.stop()
        play(streamUrl = streamUrl, resumePositionMs = 0L, isLive = true)
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        val duration = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, duration)
        player.seekTo(target)
        refreshProgress()
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        player.seekTo(positionMs.coerceAtLeast(0L))
        refreshProgress()
    }

    fun refreshProgress(includeNerdStats: Boolean = false) {
        val player = exoPlayer ?: return
        _progress.value = PlaybackProgress(
            currentPositionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L } ?: 0L,
        )
        if (!includeNerdStats) return

        val vFmt = player.videoFormat
        val aFmt = player.audioFormat
        val resolution = if (vFmt != null && vFmt.width > 0 && vFmt.height > 0) {
            "${vFmt.width}x${vFmt.height}"
        } else {
            "--"
        }
        val fps = if (vFmt != null && vFmt.frameRate > 0f) {
            String.format(Locale.US, "%.2f fps", vFmt.frameRate)
        } else {
            "--"
        }
        val videoCodec = vFmt?.codecs?.takeIf { it.isNotBlank() }
            ?: vFmt?.sampleMimeType
            ?: "--"
        val videoBitrate = if (vFmt != null && vFmt.bitrate > 0) {
            String.format(Locale.US, "%.2f Mbps", vFmt.bitrate / 1_000_000f)
        } else {
            "--"
        }
        val audioCodec = aFmt?.codecs?.takeIf { it.isNotBlank() }
            ?: aFmt?.sampleMimeType
            ?: "--"
        val audioFormat = buildString {
            if (aFmt != null && aFmt.channelCount > 0) append("${aFmt.channelCount}ch")
            if (aFmt != null && aFmt.sampleRate > 0) {
                if (isNotEmpty()) append(" • ")
                append("${aFmt.sampleRate} Hz")
            }
            if (aFmt != null && aFmt.bitrate > 0) {
                if (isNotEmpty()) append(" • ")
                append("${aFmt.bitrate / 1000} kbps")
            }
        }.ifBlank { "--" }
        val bufferedAheadMs = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
        val bufferedAheadSec = String.format(Locale.US, "%.1f s", bufferedAheadMs / 1000f)
        val dropped = player.videoDecoderCounters?.droppedBufferCount ?: 0
        val host = currentStreamUrl?.let { runCatching { Uri.parse(it).host }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
            ?: "--"
        val subtitlesSummary = buildSubtitlesSummary(
            diagnostics = _state.value.subtitleDiagnostics,
            external = activeExternalSubtitle,
        )

        _nerdStats.value = PlayerNerdStats(
            resolution = resolution,
            fps = fps,
            videoCodec = videoCodec,
            videoBitrate = videoBitrate,
            audioCodec = audioCodec,
            audioFormat = audioFormat,
            subtitlesSummary = subtitlesSummary,
            bufferedAheadSec = bufferedAheadSec,
            bufferedPercent = player.bufferedPercentage,
            droppedFrames = dropped,
            streamHost = host,
            userAgent = activeUserAgent,
            bufferPreset = activeBufferPreset,
        )
    }

    fun selectVideoTrack(option: MediaTrackOption?) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
    }

    fun selectAudioTrack(option: MediaTrackOption) {
        val player = exoPlayer ?: return
        val groups = player.currentTracks.groups
        val group = groups.getOrNull(option.groupIndex) ?: return
        val params = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        player.trackSelectionParameters = params
    }

    fun selectSubtitleTrack(option: MediaTrackOption?) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        activeExternalSubtitle = null
        _state.update { it.copy(activeExternalSubtitle = null) }
        player.trackSelectionParameters = builder.build()
    }

    fun setAudioBoostDb(db: Int) {
        val clamped = db.coerceIn(0, 16)
        _state.update { it.copy(audioBoostDb = clamped) }
        val sessionId = exoPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
        applyLoudnessEnhancer(sessionId, clamped)
    }

    private fun applyLoudnessEnhancer(audioSessionId: Int, boostDb: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        runCatching {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            }
            loudnessEnhancer?.apply {
                setTargetGain(boostDb * 100) // millibels (1 dB = 100 mB)
                enabled = boostDb > 0
            }
        }
    }

    fun release() {
        activeExternalSubtitle = null
        _progress.value = PlaybackProgress()
        _nerdStats.value = PlayerNerdStats()
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            applyLoudnessEnhancer(audioSessionId, _state.value.audioBoostDb)
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(isBuffering = playbackState == Player.STATE_BUFFERING)
            }
            val duration = exoPlayer?.duration?.takeIf { d -> d != C.TIME_UNSET && d > 0L }
            if (duration != null) {
                _progress.update { it.copy(durationMs = duration) }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val video = extractVideoTracks(tracks)
            val hasVideoOverride = exoPlayer?.trackSelectionParameters?.overrides?.values
                ?.any { it.type == C.TRACK_TYPE_VIDEO } == true
            val audio = extractTracks(tracks, C.TRACK_TYPE_AUDIO)
            val subtitles = extractTracks(tracks, C.TRACK_TYPE_TEXT)
            val diagnostics = extractSubtitleDiagnostics(tracks)
            val subsDisabled = subtitles.none { it.isSelected }
            _state.update {
                it.copy(
                    videoTracks = video,
                    isVideoQualityAuto = !hasVideoOverride,
                    audioTracks = audio,
                    subtitleTracks = subtitles,
                    subtitlesDisabled = subsDisabled,
                    subtitleDiagnostics = diagnostics,
                )
            }
            _nerdStats.update {
                it.copy(subtitlesSummary = buildSubtitlesSummary(diagnostics, activeExternalSubtitle))
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Playback error (${error.errorCodeName})",
                )
            }
        }
    }

    private fun extractVideoTracks(tracks: Tracks): List<MediaTrackOption> {
        val items = mutableListOf<Triple<Int, Int, MediaTrackOption>>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == C.TRACK_TYPE_VIDEO) {
                for (trackIdx in 0 until group.length) {
                    if (!group.isTrackSupported(trackIdx)) continue
                    val format = group.getTrackFormat(trackIdx)
                    val height = format.height.takeIf { it > 0 } ?: 0
                    val bitrate = format.bitrate.takeIf { it > 0 } ?: 0
                    val resLabel = when {
                        height > 0 -> "${height}p"
                        format.width > 0 -> "${format.width}w"
                        else -> "Video ${items.size + 1}"
                    }
                    val bitrateLabel = if (bitrate > 0) {
                        String.format(Locale.US, " • %.1f Mbps", bitrate / 1_000_000f)
                    } else {
                        ""
                    }
                    items.add(
                        Triple(
                            height,
                            bitrate,
                            MediaTrackOption(
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = "$resLabel$bitrateLabel",
                                language = null,
                                isSelected = group.isTrackSelected(trackIdx),
                            ),
                        ),
                    )
                }
            }
        }
        return items
            .sortedWith(compareByDescending<Triple<Int, Int, MediaTrackOption>> { it.first }.thenByDescending { it.second })
            .map { it.third }
    }

    private fun extractTracks(tracks: Tracks, trackType: Int): List<MediaTrackOption> {
        val result = mutableListOf<MediaTrackOption>()
        val displayLocale = AppLanguage.fromCode(userPreferencesDataStore.currentAppLanguageCode())
            .resolveLocale(context.systemDefaultLocale())
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == trackType) {
                for (trackIdx in 0 until group.length) {
                    if (!group.isTrackSupported(trackIdx)) continue
                    val format = group.getTrackFormat(trackIdx)
                    val lang = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
                    val displayLang = lang?.let {
                        Locale.forLanguageTag(it).getDisplayLanguage(displayLocale)
                            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString() }
                            .ifBlank { it }
                    }
                    val label = format.label?.takeIf { it.isNotBlank() }
                        ?: displayLang
                        ?: "Track ${result.size + 1}"
                    result.add(
                        MediaTrackOption(
                            groupIndex = groupIdx,
                            trackIndex = trackIdx,
                            label = label,
                            language = lang,
                            isSelected = group.isTrackSelected(trackIdx),
                        ),
                    )
                }
            }
        }
        return result
    }

    private fun extractSubtitleDiagnostics(tracks: Tracks): List<String> {
        val entries = mutableListOf<String>()
        tracks.groups.forEach { group ->
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (trackIdx in 0 until group.length) {
                    val format = group.getTrackFormat(trackIdx)
                    val supported = group.isTrackSupported(trackIdx)
                    val selected = group.isTrackSelected(trackIdx)
                    val lang = format.language?.takeIf { it.isNotBlank() } ?: "und"
                    val codec = format.codecs?.takeIf { it.isNotBlank() }
                        ?: format.sampleMimeType
                        ?: "unknown"
                    val shortCodec = codec.substringAfter('/')
                    val status = when {
                        selected -> "*"
                        supported -> ""
                        else -> " [unsupported]"
                    }
                    val labelPart = format.label?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                    entries.add("$lang ($shortCodec)$labelPart$status")
                }
            }
        }
        return entries
    }

    private fun buildSubtitlesSummary(
        diagnostics: List<String>,
        external: ExternalSubtitleTrack?,
    ): String {
        val all = buildList {
            addAll(diagnostics)
            if (external != null && diagnostics.none { it.contains(external.label) }) {
                add("${external.language ?: "ext"} (${external.label}) [ext]")
            }
        }
        return if (all.isEmpty()) {
            "--"
        } else {
            "${all.size}: ${all.joinToString(", ")}"
        }
    }

    private fun inferMimeType(url: String): String? {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            clean.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            clean.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            else -> null
        }
    }
}
