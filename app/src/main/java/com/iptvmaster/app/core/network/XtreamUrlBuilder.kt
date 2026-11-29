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

    fun xmltvUrl(serverUrl: String, username: String, password: String): String =
        "${normalizeServerBaseUrl(serverUrl)}/xmltv.php?username=${username.trim()}&password=${password.trim()}"

    fun liveStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: Long,
        extension: String = "m3u8",
    ): String {
        val ext = extension.trim().trimStart('.').ifEmpty { "m3u8" }
        return "${normalizeServerBaseUrl(serverUrl)}/live/${username.trim()}/${password.trim()}/$streamId.$ext"
    }

    fun vodStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: Long,
        extension: String = "mp4",
    ): String {
        val ext = extension.trim().trimStart('.').ifEmpty { "mp4" }
        return "${normalizeServerBaseUrl(serverUrl)}/movie/${username.trim()}/${password.trim()}/$streamId.$ext"
    }

    fun seriesEpisodeUrl(
        serverUrl: String,
        username: String,
        password: String,
        episodeId: Long,
        extension: String = "mp4",
    ): String {
        val ext = extension.trim().trimStart('.').ifEmpty { "mp4" }
        return "${normalizeServerBaseUrl(serverUrl)}/series/${username.trim()}/${password.trim()}/$episodeId.$ext"
    }
}
