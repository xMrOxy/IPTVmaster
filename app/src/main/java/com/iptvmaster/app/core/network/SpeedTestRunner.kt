package com.iptvmaster.app.core.network

import com.iptvmaster.app.core.common.DispatcherProvider
import java.net.URI
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink

enum class SpeedTestPhase {
    CONNECTING,
    PING,
    DOWNLOADING,
    UPLOADING,
}

sealed interface SpeedTestState {
    data object Idle : SpeedTestState
    data class Running(
        val phaseType: SpeedTestPhase,
        val phaseHost: String,
        val pingSampleIndex: Int = 0,
        val pingTotalSamples: Int = 0,
        val progress: Float,
        val pingServerHost: String,
        val pingMs: Long? = null,
        val jitterMs: Double? = null,
        val currentGaugeMbps: Double = 0.0,
        val downloadMbps: Double? = null,
        val uploadMbps: Double? = null,
        val isUploadPhase: Boolean = false,
    ) : SpeedTestState

    data class Completed(
        val pingServerHost: String,
        val pingMs: Long,
        val pingMinMs: Long,
        val pingMaxMs: Long,
        val jitterMs: Double,
        val packetLossPercent: Int,
        val downloadMbps: Double,
        val downloadPeakMbps: Double,
        val downloadedMb: Double,
        val uploadMbps: Double,
        val uploadedMb: Double,
    ) : SpeedTestState

    data class Error(val message: String) : SpeedTestState
}

@Singleton
class SpeedTestRunner @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
) {
    fun runSpeedTest(serverBaseUrl: String? = null): Flow<SpeedTestState> = channelFlow {
        val pingTarget = serverBaseUrl?.takeIf { it.startsWith("http") } ?: DEFAULT_PING_URL
        val pingHost = runCatching { URI(pingTarget).host }.getOrNull().orEmpty().ifBlank { "1.1.1.1" }

        send(
            SpeedTestState.Running(
                phaseType = SpeedTestPhase.CONNECTING,
                phaseHost = pingHost,
                progress = 0.05f,
                pingServerHost = pingHost,
            ),
        )

        val pingStats = measurePingStats(pingTarget) { idx, latestPing, currentJitter ->
            send(
                SpeedTestState.Running(
                    phaseType = SpeedTestPhase.PING,
                    phaseHost = pingHost,
                    pingSampleIndex = idx + 1,
                    pingTotalSamples = PING_SAMPLES,
                    progress = 0.05f + ((idx + 1).toFloat() / PING_SAMPLES) * 0.15f,
                    pingServerHost = pingHost,
                    pingMs = latestPing,
                    jitterMs = currentJitter,
                ),
            )
        }

        val dlStats = measureMultiStreamDownload(
            scope = this,
            pingHost = pingHost,
            pingStats = pingStats,
        )

        val ulStats = measureMultiStreamUpload(
            scope = this,
            pingHost = pingHost,
            pingStats = pingStats,
            downloadMbps = dlStats.avgMbps,
        )

        send(
            SpeedTestState.Completed(
                pingServerHost = pingHost,
                pingMs = pingStats.avgMs,
                pingMinMs = pingStats.minMs,
                pingMaxMs = pingStats.maxMs,
                jitterMs = pingStats.jitterMs,
                packetLossPercent = pingStats.lossPercent,
                downloadMbps = dlStats.avgMbps,
                downloadPeakMbps = dlStats.peakMbps,
                downloadedMb = dlStats.totalMb,
                uploadMbps = ulStats.avgMbps,
                uploadedMb = ulStats.totalMb,
            ),
        )
    }.flowOn(dispatchers.io)

    private data class PingStats(
        val avgMs: Long,
        val minMs: Long,
        val maxMs: Long,
        val jitterMs: Double,
        val lossPercent: Int,
    )

    private data class TransferStats(
        val avgMbps: Double,
        val peakMbps: Double,
        val totalMb: Double,
    )

    private suspend fun measurePingStats(
        url: String,
        onSample: suspend (idx: Int, latestMs: Long, jitterMs: Double) -> Unit,
    ): PingStats {
        val req = Request.Builder().url(url).head().build()
        val samples = mutableListOf<Long>()
        var failures = 0
        repeat(PING_SAMPLES) { idx ->
            val startNs = System.nanoTime()
            val result = runCatching {
                okHttpClient.newCall(req).execute().use { /* close */ }
                ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            }
            if (result.isSuccess) {
                val rtt = result.getOrThrow()
                samples.add(rtt)
                onSample(idx, rtt, computeJitter(samples))
            } else {
                failures++
            }
            delay(100L)
        }
        val loss = ((failures * 100.0) / PING_SAMPLES).toInt()
        return if (samples.isEmpty()) {
            PingStats(0L, 0L, 0L, 0.0, 100)
        } else {
            PingStats(
                avgMs = samples.average().toLong(),
                minMs = samples.min(),
                maxMs = samples.max(),
                jitterMs = computeJitter(samples),
                lossPercent = loss,
            )
        }
    }

    private fun computeJitter(samples: List<Long>): Double {
        if (samples.size < 2) return 0.0
        var diffSum = 0.0
        for (i in 1 until samples.size) {
            diffSum += abs(samples[i] - samples[i - 1]).toDouble()
        }
        return diffSum / (samples.size - 1)
    }

    private suspend fun measureMultiStreamDownload(
        scope: ProducerScope<SpeedTestState>,
        pingHost: String,
        pingStats: PingStats,
    ): TransferStats = coroutineScope {
        val totalBytes = AtomicLong(0L)
        val activeCalls = Collections.synchronizedList(mutableListOf<Call>())
        val startNs = System.nanoTime()
        val endNs = startNs + DOWNLOAD_DURATION_MS * 1_000_000L
        var peakMbps = 0.0
        var smoothedMbps = 0.0

        val tickerJob = launch {
            var prevBytes = 0L
            var prevNs = startNs
            while (isActive && System.nanoTime() < endNs) {
                delay(TICK_MS)
                val nowNs = System.nanoTime()
                val curBytes = totalBytes.get()
                val deltaBytes = (curBytes - prevBytes).coerceAtLeast(0L)
                val deltaNs = (nowNs - prevNs).coerceAtLeast(1L)
                val instantMbps = bytesToMbps(deltaBytes, deltaNs)
                if (curBytes > 0L) {
                    peakMbps = max(peakMbps, instantMbps)
                    smoothedMbps = if (smoothedMbps == 0.0) instantMbps else smoothedMbps * 0.55 + instantMbps * 0.45
                }
                val fraction = ((nowNs - startNs).toFloat() / (DOWNLOAD_DURATION_MS * 1_000_000f)).coerceIn(0f, 1f)
                scope.trySend(
                    SpeedTestState.Running(
                        phaseType = SpeedTestPhase.DOWNLOADING,
                        phaseHost = CDN_HOST,
                        progress = 0.20f + fraction * 0.40f,
                        pingServerHost = pingHost,
                        pingMs = pingStats.avgMs,
                        jitterMs = pingStats.jitterMs,
                        currentGaugeMbps = smoothedMbps,
                        downloadMbps = smoothedMbps,
                        isUploadPhase = false,
                    ),
                )
                prevBytes = curBytes
                prevNs = nowNs
            }
        }

        val workerJobs = (1..PARALLEL_STREAMS).map { workerIdx ->
            launch(dispatchers.io) {
                val buffer = ByteArray(16 * 1024)
                var urlIdx = 0
                while (isActive && System.nanoTime() < endNs) {
                    currentCoroutineContext().ensureActive()
                    val url = DOWNLOAD_URLS[urlIdx % DOWNLOAD_URLS.size]
                    val req = Request.Builder()
                        .url(url)
                        .get()
                        .build()
                    val call = okHttpClient.newCall(req)
                    activeCalls.add(call)
                    var succeeded = false
                    try {
                        call.execute().use { resp ->
                            if (!resp.isSuccessful) {
                                urlIdx++
                                return@use
                            }
                            succeeded = true
                            val input = resp.body?.byteStream() ?: return@use
                            while (isActive && System.nanoTime() < endNs) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (read > 0) {
                                    totalBytes.addAndGet(read.toLong())
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        urlIdx++
                    } finally {
                        call.cancel()
                        activeCalls.remove(call)
                    }
                    if (!succeeded) {
                        delay(150L)
                    }
                }
            }
        }

        var measuredElapsedNs = DOWNLOAD_DURATION_MS * 1_000_000L
        try {
            delay(DOWNLOAD_DURATION_MS)
            measuredElapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1L)
        } finally {
            activeCalls.toList().forEach { it.cancel() }
            workerJobs.forEach { it.cancel() }
            tickerJob.cancel()
            workerJobs.forEach { it.join() }
            tickerJob.join()
        }

        val bytes = totalBytes.get()
        val avgMbps = bytesToMbps(bytes, measuredElapsedNs)
        TransferStats(
            avgMbps = avgMbps,
            peakMbps = max(peakMbps, avgMbps),
            totalMb = bytes / (1024.0 * 1024.0),
        )
    }

    private suspend fun measureMultiStreamUpload(
        scope: ProducerScope<SpeedTestState>,
        pingHost: String,
        pingStats: PingStats,
        downloadMbps: Double,
    ): TransferStats = coroutineScope {
        val sentBytes = AtomicLong(0L)
        val activeCalls = Collections.synchronizedList(mutableListOf<Call>())
        val startNs = System.nanoTime()
        val endNs = startNs + UPLOAD_DURATION_MS * 1_000_000L
        var peakMbps = 0.0
        var smoothedMbps = 0.0

        val tickerJob = launch {
            var prevBytes = 0L
            var prevNs = startNs
            while (isActive && System.nanoTime() < endNs) {
                delay(TICK_MS)
                val nowNs = System.nanoTime()
                val curBytes = sentBytes.get()
                val deltaBytes = (curBytes - prevBytes).coerceAtLeast(0L)
                val deltaNs = (nowNs - prevNs).coerceAtLeast(1L)
                val instantMbps = bytesToMbps(deltaBytes, deltaNs)
                if (curBytes > 0L) {
                    peakMbps = max(peakMbps, instantMbps)
                    smoothedMbps = if (smoothedMbps == 0.0) instantMbps else smoothedMbps * 0.55 + instantMbps * 0.45
                }
                val fraction = ((nowNs - startNs).toFloat() / (UPLOAD_DURATION_MS * 1_000_000f)).coerceIn(0f, 1f)
                scope.trySend(
                    SpeedTestState.Running(
                        phaseType = SpeedTestPhase.UPLOADING,
                        phaseHost = CDN_HOST,
                        progress = 0.60f + fraction * 0.40f,
                        pingServerHost = pingHost,
                        pingMs = pingStats.avgMs,
                        jitterMs = pingStats.jitterMs,
                        currentGaugeMbps = smoothedMbps,
                        downloadMbps = downloadMbps,
                        uploadMbps = smoothedMbps,
                        isUploadPhase = true,
                    ),
                )
                prevBytes = curBytes
                prevNs = nowNs
            }
        }

        val workerJobs = (1..PARALLEL_STREAMS).map {
            launch(dispatchers.io) {
                val data = ByteArray(16 * 1024) { 0x55 }
                val requestBody = object : RequestBody() {
                    override fun contentType() = "application/octet-stream".toMediaType()
                    override fun contentLength(): Long = -1L
                    override fun writeTo(sink: BufferedSink) {
                        while (System.nanoTime() < endNs && !Thread.currentThread().isInterrupted) {
                            sink.write(data)
                            sentBytes.addAndGet(data.size.toLong())
                        }
                        sink.flush()
                    }
                }
                val req = Request.Builder()
                    .url(UPLOAD_TEST_URL)
                    .header("Cache-Control", "no-cache")
                    .post(requestBody)
                    .build()
                val call = okHttpClient.newCall(req)
                activeCalls.add(call)
                try {
                    call.execute().use { resp ->
                        resp.body?.close()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Expected when call.cancel() fires at cutoff time
                } finally {
                    call.cancel()
                    activeCalls.remove(call)
                }
            }
        }

        var measuredElapsedNs = UPLOAD_DURATION_MS * 1_000_000L
        try {
            delay(UPLOAD_DURATION_MS)
            measuredElapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1L)
        } finally {
            activeCalls.toList().forEach { it.cancel() }
            workerJobs.forEach { it.cancel() }
            tickerJob.cancel()
            workerJobs.forEach { it.join() }
            tickerJob.join()
        }

        val bytes = sentBytes.get()
        val avgMbps = bytesToMbps(bytes, measuredElapsedNs)
        TransferStats(
            avgMbps = avgMbps,
            peakMbps = max(peakMbps, avgMbps),
            totalMb = bytes / (1024.0 * 1024.0),
        )
    }

    private fun bytesToMbps(bytes: Long, elapsedNs: Long): Double {
        if (bytes <= 0L || elapsedNs <= 0L) return 0.0
        val seconds = elapsedNs / 1_000_000_000.0
        return (bytes * 8.0) / (seconds * 1_000_000.0)
    }

    companion object {
        private const val PING_SAMPLES = 8
        private const val PARALLEL_STREAMS = 4
        private const val TICK_MS = 120L
        private const val DOWNLOAD_DURATION_MS = 6_000L
        private const val UPLOAD_DURATION_MS = 5_000L
        private const val CDN_HOST = "speed.cloudflare.com"
        private const val DEFAULT_PING_URL = "https://1.1.1.1/cdn-cgi/trace"
        private val DOWNLOAD_URLS = listOf(
            "https://speed.cloudflare.com/__down?bytes=10000000",
            "https://speed.cloudflare.com/__down?bytes=25000000",
            "https://proof.ovh.net/files/10Mb.dat",
        )
        private const val UPLOAD_TEST_URL = "https://speed.cloudflare.com/__up"
    }
}
