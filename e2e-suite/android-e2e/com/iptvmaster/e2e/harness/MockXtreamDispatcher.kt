package com.iptvmaster.e2e.harness

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class MockXtreamDispatcher(
    @Volatile var expectedUsername: String? = null,
    @Volatile var expectedPassword: String? = null,
) : Dispatcher() {

    enum class AuthMode {
        VALID,
        DISABLED,
        STRING_BOOL_VARIANT,
        HTTP_500,
        MALFORMED_JSON,
    }

    enum class XmltvMode {
        VALID,
        GZIP_RAW,
        GZIP_CONTENT_ENCODING,
        MISSING_STOP,
        INVALID_AUTH_JSON,
        HTTP_404,
        HTTP_500,
    }

    enum class M3uMode {
        VALID,
        MALFORMED_BOM_CRLF,
        EXTGRP_EXTVLCOPT,
        MIXED,
        LARGE,
        HTTP_401,
    }

    enum class ShortEpgMode {
        BASE64,
        PLAINTEXT,
        EMPTY,
    }

    @Volatile var authMode: AuthMode = AuthMode.VALID
    @Volatile var authVariantIndex: Int = 0
    @Volatile var xmltvMode: XmltvMode = XmltvMode.VALID
    @Volatile var m3uMode: M3uMode = M3uMode.VALID
    @Volatile var shortEpgMode: ShortEpgMode = ShortEpgMode.BASE64
    @Volatile var scaleCount: Int? = null
    @Volatile var simulateTsToHlsRedirect: Boolean = false

    val statusOverridesByPathOrAction: MutableMap<String, Int> = ConcurrentHashMap()
    val recordedRequests: CopyOnWriteArrayList<RecordedRequest> = CopyOnWriteArrayList()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun reset() {
        authMode = AuthMode.VALID
        authVariantIndex = 0
        xmltvMode = XmltvMode.VALID
        m3uMode = M3uMode.VALID
        shortEpgMode = ShortEpgMode.BASE64
        scaleCount = null
        expectedUsername = null
        expectedPassword = null
        simulateTsToHlsRedirect = false
        statusOverridesByPathOrAction.clear()
        recordedRequests.clear()
    }

    fun requestsForAction(action: String): List<RecordedRequest> =
        recordedRequests.filter { req ->
            req.requestUrl?.queryParameter("action") == action
        }

    override fun dispatch(request: RecordedRequest): MockResponse {
        recordedRequests += request
        val url = request.requestUrl ?: return MockResponse().setResponseCode(400).setBody("Missing request URL")
        val path = url.encodedPath
        val action = url.queryParameter("action")

        if (!action.isNullOrBlank()) {
            statusOverridesByPathOrAction[action]?.let { code ->
                return MockResponse().setResponseCode(code).setBody("Forced status $code for action=$action")
            }
        }
        statusOverridesByPathOrAction[path]?.let { code ->
            return MockResponse().setResponseCode(code).setBody("Forced status $code for path=$path")
        }

        return when {
            path == "/player_api.php" || path.endsWith("/player_api.php") -> dispatchPlayerApi(url, action)
            path == "/xmltv.php" || path.endsWith("/xmltv.php") || path.endsWith(".xml") || path.endsWith(".xml.gz") ->
                dispatchXmltv(url, path)
            path == "/get.php" || path.endsWith("/get.php") || path.endsWith(".m3u") ->
                dispatchM3u(url)
            path.startsWith("/live/") || path.startsWith("/movie/") || path.startsWith("/series/") || path.startsWith("/stream/") ->
                dispatchMediaStream(url, path)
            else -> MockResponse().setResponseCode(404).setBody("Not Found: $path")
        }
    }

    private fun credentialsMismatch(url: HttpUrl): Boolean {
        val u = expectedUsername
        val p = expectedPassword
        if (u == null && p == null) return false
        val actualUser = url.queryParameter("username")
        val actualPass = url.queryParameter("password")
        return (u != null && actualUser != u) || (p != null && actualPass != p)
    }

    private fun jsonResponse(body: String, code: Int = 200): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .setBody(body)

    private fun jsonBufferResponse(buffer: Buffer, code: Int = 200): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .setBody(buffer)

    private fun dispatchPlayerApi(url: HttpUrl, action: String?): MockResponse {
        when (authMode) {
            AuthMode.HTTP_500 -> return MockResponse().setResponseCode(500).setBody("Internal Server Error")
            AuthMode.MALFORMED_JSON -> return jsonResponse("{invalid")
            AuthMode.DISABLED -> return jsonResponse(E2eFixtures.xtream("auth_disabled.json"))
            else -> Unit
        }

        if (credentialsMismatch(url)) {
            return jsonResponse(E2eFixtures.xtream("auth_disabled.json"))
        }

        return when (action) {
            null, "" -> {
                if (authMode == AuthMode.STRING_BOOL_VARIANT) {
                    val variants = json.parseToJsonElement(E2eFixtures.xtream("auth_string_bool_variants.json")).jsonArray
                    val idx = authVariantIndex.coerceIn(0, variants.lastIndex)
                    jsonResponse(variants[idx].toString())
                } else {
                    jsonResponse(E2eFixtures.xtream("auth_valid.json"))
                }
            }
            "get_live_categories" -> jsonResponse(E2eFixtures.xtream("categories_live.json"))
            "get_vod_categories" -> jsonResponse(E2eFixtures.xtream("categories_vod.json"))
            "get_series_categories" -> jsonResponse(E2eFixtures.xtream("categories_series.json"))
            "get_live_streams" -> {
                val count = scaleCount
                if (count != null) {
                    val base = "http://${url.host}:${url.port}"
                    jsonBufferResponse(LargeDatasetGenerator.generateLiveStreamsJson(count = count, baseUrl = base))
                } else {
                    val raw = E2eFixtures.xtream("live_streams.json")
                    jsonResponse(filterByCategoryId(raw, url.queryParameter("category_id")))
                }
            }
            "get_vod_streams" -> {
                val count = scaleCount
                if (count != null) {
                    jsonBufferResponse(LargeDatasetGenerator.generateVodStreamsJson(count = count))
                } else {
                    val raw = E2eFixtures.xtream("vod_streams.json")
                    jsonResponse(filterByCategoryId(raw, url.queryParameter("category_id")))
                }
            }
            "get_series" -> {
                val count = scaleCount
                if (count != null) {
                    jsonBufferResponse(LargeDatasetGenerator.generateSeriesListJson(count = count))
                } else {
                    val raw = E2eFixtures.xtream("series_list.json")
                    jsonResponse(filterByCategoryId(raw, url.queryParameter("category_id")))
                }
            }
            "get_vod_info" -> {
                val body = when (url.queryParameter("vod_id")) {
                    "5001" -> E2eFixtures.xtream("vod_info_valid.json")
                    "5003" -> E2eFixtures.xtream("vod_info_php_empty_array.json")
                    "5004" -> E2eFixtures.xtream("vod_info_nested_php_quirks.json")
                    else -> "{}"
                }
                jsonResponse(body)
            }
            "get_series_info" -> {
                val body = when (url.queryParameter("series_id")) {
                    "3001" -> E2eFixtures.xtream("series_info_valid.json")
                    "3003" -> E2eFixtures.xtream("series_info_php_quirks.json")
                    "2147483701" -> E2eFixtures.xtream("series_info_seasons_empty_array.json")
                    else -> "{}"
                }
                jsonResponse(body)
            }
            "get_short_epg" -> {
                val raw = when (shortEpgMode) {
                    ShortEpgMode.BASE64 -> E2eFixtures.xtream("short_epg_base64.json")
                    ShortEpgMode.PLAINTEXT -> E2eFixtures.xtream("short_epg_plaintext.json")
                    ShortEpgMode.EMPTY -> """{"epg_listings":[]}"""
                }
                val limit = url.queryParameter("limit")?.toIntOrNull()
                jsonResponse(sliceEpgListings(raw, limit))
            }
            "get_simple_data_table" -> {
                if (shortEpgMode == ShortEpgMode.EMPTY) {
                    jsonResponse("""{"epg_listings":[]}""")
                } else {
                    jsonResponse(E2eFixtures.xtream("simple_data_table.json"))
                }
            }
            else -> jsonResponse("[]")
        }
    }

    private fun rawGzipXmltvResponse(): MockResponse {
        val gzBytes = E2eFixtures.xmltvBytes("sample.xml.gz")
        return MockResponse()
            .setResponseCode(200)
            .addHeader("Content-Type", "application/x-gzip")
            .setBody(Buffer().write(gzBytes))
    }

    private fun dispatchXmltv(url: HttpUrl, path: String): MockResponse {
        if (credentialsMismatch(url)) {
            return jsonResponse(E2eFixtures.readText("xmltv/invalid_auth_json.xml"))
        }

        return when (xmltvMode) {
            XmltvMode.GZIP_RAW -> rawGzipXmltvResponse()
            XmltvMode.GZIP_CONTENT_ENCODING -> {
                val gzBytes = E2eFixtures.xmltvBytes("sample.xml.gz")
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/xml; charset=utf-8")
                    .addHeader("Content-Encoding", "gzip")
                    .setBody(Buffer().write(gzBytes))
            }
            XmltvMode.MISSING_STOP -> MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/xml; charset=utf-8")
                .setBody(E2eFixtures.readText("xmltv/missing_stop.xml"))
            XmltvMode.INVALID_AUTH_JSON ->
                jsonResponse(E2eFixtures.readText("xmltv/invalid_auth_json.xml"))
            XmltvMode.HTTP_404 ->
                MockResponse().setResponseCode(404).setBody("XMLTV Not Found")
            XmltvMode.HTTP_500 ->
                MockResponse().setResponseCode(500).setBody("XMLTV Server Error")
            XmltvMode.VALID -> {
                if (path.endsWith(".gz")) {
                    rawGzipXmltvResponse()
                } else {
                    MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "application/xml; charset=utf-8")
                        .setBody(E2eFixtures.readText("xmltv/sample_multi_tz.xml"))
                }
            }
        }
    }

    private fun dispatchM3u(url: HttpUrl): MockResponse {
        if (m3uMode == M3uMode.HTTP_401 || credentialsMismatch(url)) {
            return MockResponse().setResponseCode(401).setBody("Unauthorized")
        }

        val dynamicBase = "http://${url.host}:${url.port}"
        if (m3uMode == M3uMode.LARGE) {
            val buf = LargeDatasetGenerator.generateM3u(
                count = scaleCount ?: 10_000,
                baseUrl = dynamicBase,
            )
            return MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/x-mpegurl; charset=utf-8")
                .setBody(buf)
        }

        val rawBytes = when (m3uMode) {
            M3uMode.VALID -> E2eFixtures.readBytes("m3u/sample_valid.m3u")
            M3uMode.MALFORMED_BOM_CRLF -> E2eFixtures.readBytes("m3u/malformed_quotes_bom_crlf.m3u")
            M3uMode.EXTGRP_EXTVLCOPT -> E2eFixtures.readBytes("m3u/extgrp_extvlcopt.m3u")
            M3uMode.MIXED -> E2eFixtures.readBytes("m3u/mixed_live_vod_series.m3u")
            M3uMode.LARGE, M3uMode.HTTP_401 -> error("Handled above")
        }

        // Preserve exact BOM/CRLF bytes while rewriting http://mock.iptv.test to the live MockWebServer host:port.
        val targetBytes = "http://mock.iptv.test".toByteArray(Charsets.UTF_8)
        val replacementBytes = dynamicBase.toByteArray(Charsets.UTF_8)
        val rewritten = replaceBytes(rawBytes, targetBytes, replacementBytes)

        return MockResponse()
            .setResponseCode(200)
            .addHeader("Content-Type", "application/x-mpegurl; charset=utf-8")
            .setBody(Buffer().write(rewritten))
    }

    private fun dispatchMediaStream(url: HttpUrl, path: String): MockResponse {
        if (simulateTsToHlsRedirect && path.endsWith(".ts") && !path.startsWith("/stream/")) {
            val target = "http://${url.host}:${url.port}/stream/1/manifest.m3u8"
            return MockResponse()
                .setResponseCode(302)
                .addHeader("Location", target)
        }
        if (path.endsWith(".m3u8")) {
            val playlist = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:4\n#EXTINF:4.0,\nsegment0.ts\n#EXT-X-ENDLIST\n"
            return MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/vnd.apple.mpegurl")
                .setBody(playlist)
        }
        if (path.endsWith(".ts")) {
            return MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "video/mp2t")
                .setBody(Buffer().write(ByteArray(256) { 0x47 }))
        }
        if (path.endsWith(".mp4") || path.endsWith(".mkv")) {
            return MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/octet-stream")
                .setBody(Buffer().write(ByteArray(256) { 0x47 }))
        }
        return MockResponse().setResponseCode(404).setBody("Stream not found")
    }

    private fun filterByCategoryId(rawArrayJson: String, categoryId: String?): String {
        if (categoryId.isNullOrBlank()) return rawArrayJson
        val arr = json.parseToJsonElement(rawArrayJson).jsonArray
        val filtered = JsonArray(
            arr.filter { elem ->
                val obj = elem as? JsonObject ?: return@filter false
                obj["category_id"]?.jsonPrimitive?.content == categoryId
            },
        )
        return filtered.toString()
    }

    private fun sliceEpgListings(rawJson: String, limit: Int?): String {
        if (limit == null || limit <= 0) return rawJson
        val root = json.parseToJsonElement(rawJson).jsonObject
        val listings = root["epg_listings"] as? JsonArray ?: return rawJson
        val sliced = JsonArray(listings.take(limit))
        return buildJsonObject {
            root.forEach { (k, v) ->
                if (k == "epg_listings") put(k, sliced) else put(k, v)
            }
        }.toString()
    }

    private fun replaceBytes(source: ByteArray, target: ByteArray, replacement: ByteArray): ByteArray {
        if (target.isEmpty() || source.size < target.size) return source
        val out = java.io.ByteArrayOutputStream(source.size)
        var i = 0
        while (i <= source.size - target.size) {
            var match = true
            for (j in target.indices) {
                if (source[i + j] != target[j]) {
                    match = false
                    break
                }
            }
            if (match) {
                out.write(replacement)
                i += target.size
            } else {
                out.write(source[i].toInt())
                i++
            }
        }
        while (i < source.size) {
            out.write(source[i].toInt())
            i++
        }
        return out.toByteArray()
    }
}
