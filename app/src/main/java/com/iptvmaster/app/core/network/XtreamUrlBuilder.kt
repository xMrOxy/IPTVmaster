package com.iptvmaster.app.core.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object XtreamUrlBuilder {

    private val FIRST_HTTP_URL_REGEX = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)

    fun normalizeServerBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""

        val candidate = (FIRST_HTTP_URL_REGEX.find(trimmed)?.value
            ?: trimmed.lineSequence().firstOrNull()?.trim().orEmpty())
            .trimEnd('/')

        if (candidate.isEmpty()) return ""

        val withScheme = if (candidate.startsWith("http://", ignoreCase = true) ||
            candidate.startsWith("https://", ignoreCase = true)
        ) {
            candidate
        } else {
            "http://$candidate"
        }

        val parsed = withScheme.toHttpUrlOrNull() ?: return ""
        val isDefaultPort = (parsed.scheme == "http" && parsed.port == 80) ||
            (parsed.scheme == "https" && parsed.port == 443)
        val portSuffix = if (isDefaultPort) "" else ":${parsed.port}"
        val path = parsed.encodedPath.trimEnd('/')
        val cleanPath = if (path.equals("/player_api.php", ignoreCase = true) ||
            path.equals("/get.php", ignoreCase = true)
        ) {
            ""
        } else {
            path
        }

        return "${parsed.scheme}://${parsed.host}$portSuffix$cleanPath"
    }

    fun playerApiUrl(serverUrl: String): String =
        "${normalizeServerBaseUrl(serverUrl)}/player_api.php"

    fun xmltvUrl(serverUrl: String, username: String, password: String): String {
        val base = normalizeServerBaseUrl(serverUrl).toHttpUrlOrNull() ?: return ""
        return base.newBuilder()
            .addPathSegment("xmltv.php")
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", password.trim())
            .build()
            .toString()
    }

    fun liveStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: Long,
        extension: String = "m3u8",
    ): String = buildMediaUrl(serverUrl, "live", username, password, streamId, extension, "m3u8")

    fun vodStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: Long,
        extension: String = "mp4",
    ): String = buildMediaUrl(serverUrl, "movie", username, password, streamId, extension, "mp4")

    fun seriesEpisodeUrl(
        serverUrl: String,
        username: String,
        password: String,
        episodeId: Long,
        extension: String = "mp4",
    ): String = buildMediaUrl(serverUrl, "series", username, password, episodeId, extension, "mp4")

    fun applyLiveFormat(streamUrl: String, preferredFormat: String): String {
        val targetExt = preferredFormat.trim().lowercase().trimStart('.')
        if (targetExt != "m3u8" && targetExt != "ts") return streamUrl
        val parsed = streamUrl.toHttpUrlOrNull() ?: return streamUrl
        val segments = parsed.pathSegments
        if (segments.size < 4 || !segments[segments.size - 4].equals("live", ignoreCase = true)) {
            return streamUrl
        }
        val last = segments.last()
        val updatedLast = when {
            last.endsWith(".m3u8", ignoreCase = true) -> last.dropLast(5) + ".$targetExt"
            last.endsWith(".ts", ignoreCase = true) -> last.dropLast(3) + ".$targetExt"
            else -> return streamUrl
        }
        if (updatedLast == last) return streamUrl
        return parsed.newBuilder()
            .setPathSegment(segments.lastIndex, updatedLast)
            .build()
            .toString()
    }

    private fun buildMediaUrl(
        serverUrl: String,
        kind: String,
        username: String,
        password: String,
        id: Long,
        extension: String,
        defaultExtension: String,
    ): String {
        val base = normalizeServerBaseUrl(serverUrl).toHttpUrlOrNull() ?: return ""
        val ext = extension.trim().trimStart('.').ifEmpty { defaultExtension }
        return base.newBuilder()
            .addPathSegment(kind)
            .addPathSegment(username.trim())
            .addPathSegment(password.trim())
            .addPathSegment("$id.$ext")
            .build()
            .toString()
    }
}
