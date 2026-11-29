package com.iptvmaster.e2e.harness

import okio.Buffer
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object LargeDatasetGenerator {

    fun generateXtreamCategoriesJson(
        count: Int = 20,
        prefix: String = "Category",
    ): String {
        val sb = StringBuilder(count * 64)
        sb.append('[')
        for (i in 0 until count) {
            if (i > 0) sb.append(',')
            val id = i + 1
            sb.append("""{"category_id":"$id","category_name":"$prefix $id","parent_id":0}""")
        }
        sb.append(']')
        return sb.toString()
    }

    fun generateLiveStreamsJson(
        count: Int = 10_000,
        baseUrl: String = "http://mock.iptv.test",
        categoryCount: Int = 10,
        startStreamId: Long = 2_147_483_648L,
    ): Buffer {
        val cleanBase = baseUrl.trimEnd('/')
        val buffer = Buffer()
        buffer.writeUtf8("[")
        for (i in 0 until count) {
            if (i > 0) buffer.writeUtf8(",")
            val streamId = startStreamId + i
            val num = i + 1
            val categoryId = ((i % categoryCount) + 1).toString()
            val name = if (i % 500 == 0) "TargetLiveChannel $num HD" else "Channel $num HD"
            val ext = if (i % 2 == 0) "m3u8" else "ts"
            val archive = if (i % 3 == 0) 1 else 0
            val archiveDays = if (archive == 1) 7 else 0
            buffer.writeUtf8(
                """{"num":$num,"name":"$name","stream_type":"live","stream_id":$streamId,"stream_icon":"$cleanBase/logos/ch_$num.png","epg_channel_id":"ch_$num","added":"1735689600","is_adult":"0","category_id":"$categoryId","category_ids":[$categoryId],"custom_sid":"","tv_archive":$archive,"tv_archive_duration":$archiveDays,"container_extension":"$ext","direct_source":""}""",
            )
        }
        buffer.writeUtf8("]")
        return buffer
    }

    fun generateLiveStreamsJsonStream(
        count: Int = 10_000,
        baseUrl: String = "http://mock.iptv.test",
        categoryCount: Int = 10,
        startStreamId: Long = 2_147_483_648L,
    ): InputStream = generateLiveStreamsJson(count, baseUrl, categoryCount, startStreamId).inputStream()

    fun generateVodStreamsJson(
        count: Int = 10_000,
        categoryCount: Int = 5,
        startStreamId: Long = 2_147_500_000L,
    ): Buffer {
        val buffer = Buffer()
        buffer.writeUtf8("[")
        for (i in 0 until count) {
            if (i > 0) buffer.writeUtf8(",")
            val streamId = startStreamId + i
            val num = i + 1
            val categoryId = (101 + (i % categoryCount)).toString()
            val name = if (i % 500 == 0) "TargetVodMovie $num" else "Vod Movie $num"
            val rating = String.format(Locale.US, "%.1f", 5.0 + (i % 50) / 10.0)
            val rating5 = String.format(Locale.US, "%.2f", (5.0 + (i % 50) / 10.0) / 2.0)
            val ext = if (i % 3 == 0) "mkv" else "mp4"
            buffer.writeUtf8(
                """{"num":$num,"name":"$name","stream_type":"movie","stream_id":$streamId,"stream_icon":"https://mock.iptv.test/posters/vod_$num.jpg","rating":"$rating","rating_5based":$rating5,"added":"1735689600","is_adult":"0","category_id":"$categoryId","category_ids":[$categoryId],"container_extension":"$ext","custom_sid":"","direct_source":""}""",
            )
        }
        buffer.writeUtf8("]")
        return buffer
    }

    fun generateVodStreamsJsonStream(
        count: Int = 10_000,
        categoryCount: Int = 5,
        startStreamId: Long = 2_147_500_000L,
    ): InputStream = generateVodStreamsJson(count, categoryCount, startStreamId).inputStream()

    fun generateSeriesListJson(
        count: Int = 1_000,
        categoryCount: Int = 2,
        startSeriesId: Long = 2_147_600_000L,
    ): Buffer {
        val buffer = Buffer()
        buffer.writeUtf8("[")
        for (i in 0 until count) {
            if (i > 0) buffer.writeUtf8(",")
            val seriesId = startSeriesId + i
            val num = i + 1
            val categoryId = (201 + (i % categoryCount)).toString()
            val name = if (i % 100 == 0) "TargetSeries $num" else "Series Show $num"
            val rating = String.format(Locale.US, "%.1f", 6.0 + (i % 40) / 10.0)
            buffer.writeUtf8(
                """{"num":$num,"name":"$name","series_id":$seriesId,"cover":"https://mock.iptv.test/posters/series_$num.jpg","plot":"Plot for $name","cast":"Actor A, Actor B","director":"Director $num","genre":"Drama","releaseDate":"2024-01-01","last_modified":"1735689600","rating":"$rating","rating_5based":4.0,"backdrop_path":["https://mock.iptv.test/backdrops/series_$num.jpg"],"youtube_trailer":"","episode_run_time":"45","category_id":"$categoryId","category_ids":[$categoryId]}""",
            )
        }
        buffer.writeUtf8("]")
        return buffer
    }

    fun generateSeriesListJsonStream(
        count: Int = 1_000,
        categoryCount: Int = 2,
        startSeriesId: Long = 2_147_600_000L,
    ): InputStream = generateSeriesListJson(count, categoryCount, startSeriesId).inputStream()

    fun generateM3u(
        count: Int = 10_000,
        baseUrl: String = "http://mock.iptv.test",
        groupCount: Int = 10,
        includeVodAndSeries: Boolean = false,
    ): Buffer {
        val cleanBase = baseUrl.trimEnd('/')
        val buffer = Buffer()
        buffer.writeUtf8("#EXTM3U x-tvg-url=\"$cleanBase/xmltv.php\"\r\n")
        for (i in 0 until count) {
            val num = i + 1
            val group = "Group ${(i % groupCount) + 1}"
            val name = if (i % 500 == 0) "TargetM3uChannel $num HD" else "M3U Channel $num"
            if (includeVodAndSeries && i % 10 == 8) {
                buffer.writeUtf8(
                    "#EXTINF:-1 tvg-id=\"\" tvg-name=\"$name Movie\" tvg-logo=\"$cleanBase/posters/m_$num.jpg\" group-title=\"Movies\",$name Movie\r\n",
                )
                buffer.writeUtf8("$cleanBase/movie/demo_user/demo_pass/${2_147_500_000L + i}.mp4\r\n")
            } else if (includeVodAndSeries && i % 10 == 9) {
                buffer.writeUtf8(
                    "#EXTINF:-1 tvg-id=\"\" tvg-name=\"$name S01E01\" tvg-logo=\"$cleanBase/posters/s_$num.jpg\" group-title=\"Series\",$name S01E01\r\n",
                )
                buffer.writeUtf8("$cleanBase/series/demo_user/demo_pass/${2_147_600_000L + i}.mkv\r\n")
            } else {
                val ext = if (i % 2 == 0) "m3u8" else "ts"
                buffer.writeUtf8(
                    "#EXTINF:-1 tvg-id=\"ch_$num\" tvg-name=\"$name\" tvg-logo=\"$cleanBase/logos/ch_$num.png\" group-title=\"$group\",$name\r\n",
                )
                buffer.writeUtf8("$cleanBase/live/demo_user/demo_pass/${2_147_483_648L + i}.$ext\r\n")
            }
        }
        return buffer
    }

    fun generateM3uStream(
        count: Int = 10_000,
        baseUrl: String = "http://mock.iptv.test",
        groupCount: Int = 10,
        includeVodAndSeries: Boolean = false,
    ): InputStream = generateM3u(count, baseUrl, groupCount, includeVodAndSeries).inputStream()

    fun generateXmltv(
        channelCount: Int = 200,
        programsPerChannel: Int = 50,
        baseEpochSec: Long = 1_795_780_000L,
    ): Buffer {
        val formatter = SimpleDateFormat("yyyyMMddHHmmss +0000", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val buffer = Buffer()
        buffer.writeUtf8("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<tv generator-info-name=\"LargeDatasetGenerator\">\n")
        for (c in 1..channelCount) {
            buffer.writeUtf8("  <channel id=\"ch_$c\"><display-name>Channel $c HD</display-name></channel>\n")
        }
        for (c in 1..channelCount) {
            for (p in 0 until programsPerChannel) {
                val startSec = baseEpochSec + p * 1800L
                val stopSec = startSec + 1800L
                val startStr = formatter.format(Date(startSec * 1000L))
                val stopStr = formatter.format(Date(stopSec * 1000L))
                buffer.writeUtf8(
                    "  <programme start=\"$startStr\" stop=\"$stopStr\" channel=\"ch_$c\"><title>Program $c-$p</title><desc>Description $c-$p</desc></programme>\n",
                )
            }
        }
        buffer.writeUtf8("</tv>\n")
        return buffer
    }

    fun generateXmltvStream(
        channelCount: Int = 200,
        programsPerChannel: Int = 50,
        baseEpochSec: Long = 1_795_780_000L,
    ): InputStream = generateXmltv(channelCount, programsPerChannel, baseEpochSec).inputStream()
}
