package com.iptvmaster.app.core.player

import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater

@UnstableApi
class IptvSubtitleParserFactory : SubtitleParser.Factory {
    private val delegate = DefaultSubtitleParserFactory()

    override fun supportsFormat(format: Format): Boolean {
        return format.sampleMimeType == MimeTypes.APPLICATION_VOBSUB ||
            delegate.supportsFormat(format)
    }

    override fun getCueReplacementBehavior(format: Format): Int {
        return if (format.sampleMimeType == MimeTypes.APPLICATION_VOBSUB) {
            Format.CUE_REPLACEMENT_BEHAVIOR_REPLACE
        } else {
            delegate.getCueReplacementBehavior(format)
        }
    }

    override fun create(format: Format): SubtitleParser {
        return if (format.sampleMimeType == MimeTypes.APPLICATION_VOBSUB) {
            VobSubSubtitleParser(format.initializationData)
        } else {
            delegate.create(format)
        }
    }
}

@UnstableApi
class IptvExtractorsFactory(
    private val subtitleParserFactory: SubtitleParser.Factory,
) : ExtractorsFactory {

    private val delegate = DefaultExtractorsFactory()
        .setSubtitleParserFactory(subtitleParserFactory)
        .setTsSubtitleFormats(
            listOf(
                Format.Builder()
                    .setSampleMimeType(MimeTypes.APPLICATION_CEA608)
                    .setAccessibilityChannel(1)
                    .build(),
            ),
        )

    override fun createExtractors(): Array<Extractor> =
        wrapExtractors(delegate.createExtractors())

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>,
    ): Array<Extractor> =
        wrapExtractors(delegate.createExtractors(uri, responseHeaders))

    private fun wrapExtractors(extractors: Array<Extractor>): Array<Extractor> {
        return Array(extractors.size) { index ->
            val extractor = extractors[index]
            if (extractor.underlyingImplementation is MatroskaExtractor) {
                SsaCompatibleMatroskaExtractor(MatroskaExtractor(subtitleParserFactory, 0))
            } else {
                extractor
            }
        }
    }
}

/**
 * Wraps [MatroskaExtractor] and rewrites legacy `S_TEXT/SSA` MKV CodecIDs to `S_TEXT/ASS`
 * in the container header so Media3 parses legacy SSA tracks with its built-in SSA/ASS parser.
 * Both identifiers are 10 ASCII bytes, so EBML element lengths and offsets stay unchanged.
 */
@UnstableApi
internal class SsaCompatibleMatroskaExtractor(
    private val delegate: MatroskaExtractor,
) : Extractor {

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun init(output: ExtractorOutput) = delegate.init(output)

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int =
        delegate.read(SsaHeaderRewritingInput(input), seekPosition)

    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)

    override fun release() = delegate.release()

    override fun getUnderlyingImplementation(): Extractor = delegate
}

@UnstableApi
internal class SsaHeaderRewritingInput(
    private val delegate: ExtractorInput,
) : ExtractorInput by delegate {

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val count = delegate.read(buffer, offset, length)
        if (count > 0 && delegate.position <= MAX_HEADER_SCAN_BYTES) {
            rewriteSsaCodecId(buffer, offset, count)
        }
        return count
    }

    override fun readFully(target: ByteArray, offset: Int, length: Int, allowEndOfInput: Boolean): Boolean {
        val ok = delegate.readFully(target, offset, length, allowEndOfInput)
        if (ok && delegate.position <= MAX_HEADER_SCAN_BYTES) {
            rewriteSsaCodecId(target, offset, length)
        }
        return ok
    }

    override fun readFully(target: ByteArray, offset: Int, length: Int) {
        delegate.readFully(target, offset, length)
        if (delegate.position <= MAX_HEADER_SCAN_BYTES) {
            rewriteSsaCodecId(target, offset, length)
        }
    }

    override fun peek(target: ByteArray, offset: Int, length: Int): Int {
        val count = delegate.peek(target, offset, length)
        if (count > 0 && delegate.peekPosition <= MAX_HEADER_SCAN_BYTES) {
            rewriteSsaCodecId(target, offset, count)
        }
        return count
    }

    override fun peekFully(target: ByteArray, offset: Int, length: Int, allowEndOfInput: Boolean): Boolean {
        val ok = delegate.peekFully(target, offset, length, allowEndOfInput)
        if (ok && delegate.peekPosition <= MAX_HEADER_SCAN_BYTES) {
            rewriteSsaCodecId(target, offset, length)
        }
        return ok
    }

    override fun peekFully(target: ByteArray, offset: Int, length: Int) {
        delegate.peekFully(target, offset, length)
        if (delegate.peekPosition <= MAX_HEADER_SCAN_BYTES) {
            rewriteSsaCodecId(target, offset, length)
        }
    }

    companion object {
        private const val MAX_HEADER_SCAN_BYTES = 4L * 1024L * 1024L
        private val SSA_CODEC_ID = "S_TEXT/SSA".toByteArray(StandardCharsets.US_ASCII)

        internal fun rewriteSsaCodecId(buffer: ByteArray, offset: Int, length: Int) {
            if (length < SSA_CODEC_ID.size) return
            val end = offset + length - SSA_CODEC_ID.size
            var i = offset
            while (i <= end) {
                var matched = true
                for (j in SSA_CODEC_ID.indices) {
                    if (buffer[i + j] != SSA_CODEC_ID[j]) {
                        matched = false
                        break
                    }
                }
                if (matched) {
                    buffer[i + 7] = 'A'.code.toByte()
                    buffer[i + 8] = 'S'.code.toByte()
                    buffer[i + 9] = 'S'.code.toByte()
                    i += SSA_CODEC_ID.size
                } else {
                    i++
                }
            }
        }
    }
}

/**
 * Pure-Kotlin Media3 [SubtitleParser] for DVD VobSub (`application/vobsub`) packets inside MKV.
 */
@UnstableApi
class VobSubSubtitleParser(
    initializationData: List<ByteArray>,
) : SubtitleParser {

    private var planeWidth = 720
    private var planeHeight = 576
    private val palette = IntArray(16) { index ->
        // Fallback grayscale palette if IDX palette is missing
        val v = (index * 17).coerceIn(0, 255)
        (v shl 16) or (v shl 8) or v
    }

    init {
        parseInitData(initializationData)
    }

    override fun getCueReplacementBehavior(): Int = Format.CUE_REPLACEMENT_BEHAVIOR_REPLACE

    override fun parse(
        data: ByteArray,
        offset: Int,
        length: Int,
        outputOptions: SubtitleParser.OutputOptions,
        output: Consumer<CuesWithTiming>,
    ) {
        val cueWithDuration = decodeSpu(data, offset, length)
        if (cueWithDuration != null) {
            val (cue, durationUs) = cueWithDuration
            output.accept(CuesWithTiming(listOf(cue), C.TIME_UNSET, durationUs))
        } else {
            output.accept(CuesWithTiming(emptyList(), C.TIME_UNSET, C.TIME_UNSET))
        }
    }

    private fun parseInitData(initializationData: List<ByteArray>) {
        val raw = initializationData.firstOrNull() ?: return
        val headerBytes = maybeInflate(raw)
        val text = String(headerBytes, StandardCharsets.UTF_8)
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("size:", ignoreCase = true) -> {
                    val dims = trimmed.substringAfter(':').trim().lowercase().split('x')
                    if (dims.size == 2) {
                        val w = dims[0].trim().toIntOrNull()
                        val h = dims[1].trim().toIntOrNull()
                        if (w != null && w in 160..3840 && h != null && h in 120..2160) {
                            planeWidth = w
                            planeHeight = h
                        }
                    }
                }
                trimmed.startsWith("palette:", ignoreCase = true) -> {
                    val colors = trimmed.substringAfter(':').split(',')
                    colors.take(16).forEachIndexed { idx, hex ->
                        val parsed = hex.trim().removePrefix("0x").removePrefix("#").toIntOrNull(16)
                        if (parsed != null) {
                            palette[idx] = parsed and 0x00FFFFFF
                        }
                    }
                }
            }
        }
    }

    private fun maybeInflate(bytes: ByteArray): ByteArray {
        if (bytes.size > MAX_VOBSUB_HEADER_BYTES) return ByteArray(0)
        if (bytes.size >= 2 && bytes[0] == 0x78.toByte()) {
            val inflater = Inflater()
            try {
                inflater.setInput(bytes)
                val out = ByteArrayOutputStream((bytes.size * 2).coerceAtMost(MAX_VOBSUB_HEADER_BYTES))
                val buf = ByteArray(1024)
                var total = 0
                while (!inflater.finished()) {
                    val n = inflater.inflate(buf)
                    if (n <= 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                    } else {
                        total += n
                        if (total > MAX_VOBSUB_HEADER_BYTES) return ByteArray(0)
                        out.write(buf, 0, n)
                    }
                }
                val inflated = out.toByteArray()
                if (inflated.isNotEmpty()) return inflated
            } catch (_: Exception) {
                // Fall back to raw bytes when not zlib-compressed
            } finally {
                inflater.end()
            }
        }
        return bytes
    }

    companion object {
        private const val MAX_VOBSUB_HEADER_BYTES = 256 * 1024
    }

    internal fun decodeSpu(data: ByteArray, offset: Int, length: Int): Pair<Cue, Long>? {
        if (length < 4 || offset + length > data.size) return null
        val end = offset + length
        val spuSize = readU16(data, offset)
        val ctrlStartOffset = readU16(data, offset + 2)
        val packetLimit = if (spuSize in 4..length) offset + spuSize else end
        var dcsqOffset = ctrlStartOffset
        if (dcsqOffset < 4 || offset + dcsqOffset + 4 > packetLimit) return null

        val colorIdx = IntArray(4) { it }
        val alphaMap = IntArray(4) { if (it == 0) 0 else 0xFF }
        var x1 = 0
        var x2 = 0
        var y1 = 0
        var y2 = 0
        var hasArea = false
        var topFieldOffset = -1
        var bottomFieldOffset = -1
        var startDateTicks = -1
        var stopDateTicks = -1

        val visited = HashSet<Int>()
        while (offset + dcsqOffset + 4 <= packetLimit && visited.add(dcsqOffset)) {
            val absDcsq = offset + dcsqOffset
            val dateTicks = readU16(data, absDcsq)
            val nextDcsqOffset = readU16(data, absDcsq + 2)
            var cmdPos = absDcsq + 4

            while (cmdPos < packetLimit) {
                val cmd = data[cmdPos++].toInt() and 0xFF
                when (cmd) {
                    0x00, 0x01 -> {
                        if (startDateTicks < 0) startDateTicks = dateTicks
                    }
                    0x02 -> {
                        if (stopDateTicks < 0) stopDateTicks = dateTicks
                    }
                    0x03 -> {
                        if (cmdPos + 2 > packetLimit) break
                        val b0 = data[cmdPos++].toInt() and 0xFF
                        val b1 = data[cmdPos++].toInt() and 0xFF
                        colorIdx[3] = (b0 ushr 4) and 0x0F
                        colorIdx[2] = b0 and 0x0F
                        colorIdx[1] = (b1 ushr 4) and 0x0F
                        colorIdx[0] = b1 and 0x0F
                    }
                    0x04 -> {
                        if (cmdPos + 2 > packetLimit) break
                        val b0 = data[cmdPos++].toInt() and 0xFF
                        val b1 = data[cmdPos++].toInt() and 0xFF
                        alphaMap[3] = ((b0 ushr 4) and 0x0F) * 17
                        alphaMap[2] = (b0 and 0x0F) * 17
                        alphaMap[1] = ((b1 ushr 4) and 0x0F) * 17
                        alphaMap[0] = (b1 and 0x0F) * 17
                    }
                    0x05 -> {
                        if (cmdPos + 6 > packetLimit) break
                        val b0 = data[cmdPos++].toInt() and 0xFF
                        val b1 = data[cmdPos++].toInt() and 0xFF
                        val b2 = data[cmdPos++].toInt() and 0xFF
                        val b3 = data[cmdPos++].toInt() and 0xFF
                        val b4 = data[cmdPos++].toInt() and 0xFF
                        val b5 = data[cmdPos++].toInt() and 0xFF
                        x1 = (b0 shl 4) or (b1 ushr 4)
                        x2 = ((b1 and 0x0F) shl 8) or b2
                        y1 = (b3 shl 4) or (b4 ushr 4)
                        y2 = ((b4 and 0x0F) shl 8) or b5
                        hasArea = true
                    }
                    0x06 -> {
                        if (cmdPos + 4 > packetLimit) break
                        topFieldOffset = readU16(data, cmdPos)
                        bottomFieldOffset = readU16(data, cmdPos + 2)
                        cmdPos += 4
                    }
                    0x07 -> {
                        if (cmdPos + 2 > packetLimit) break
                        val colConLen = readU16(data, cmdPos)
                        cmdPos += colConLen.coerceAtLeast(2)
                    }
                    0xFF -> break
                    else -> break
                }
            }

            if (nextDcsqOffset <= dcsqOffset || nextDcsqOffset == 0) break
            dcsqOffset = nextDcsqOffset
        }

        if (!hasArea || topFieldOffset < 4 || bottomFieldOffset < 4) return null
        val bmpW = x2 - x1 + 1
        val bmpH = y2 - y1 + 1
        if (bmpW !in 1..2048 || bmpH !in 1..2048) return null

        val argbPalette = IntArray(4) { i ->
            (alphaMap[i] shl 24) or palette[colorIdx[i].coerceIn(0, 15)]
        }
        val pixels = IntArray(bmpW * bmpH)

        decodeField(
            data = data,
            startPos = offset + topFieldOffset,
            endPos = packetLimit,
            pixels = pixels,
            width = bmpW,
            height = bmpH,
            startLine = 0,
            argbPalette = argbPalette,
        )
        decodeField(
            data = data,
            startPos = offset + bottomFieldOffset,
            endPos = packetLimit,
            pixels = pixels,
            width = bmpW,
            height = bmpH,
            startLine = 1,
            argbPalette = argbPalette,
        )

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, bmpW, 0, 0, bmpW, bmpH)

        val durationUs = if (stopDateTicks > startDateTicks.coerceAtLeast(0)) {
            val deltaTicks = stopDateTicks - startDateTicks.coerceAtLeast(0)
            (deltaTicks.toLong() * 1024L * 1_000_000L) / 90_000L
        } else {
            C.TIME_UNSET
        }

        val pw = planeWidth.toFloat().coerceAtLeast(1f)
        val ph = planeHeight.toFloat().coerceAtLeast(1f)
        val cue = Cue.Builder()
            .setBitmap(bitmap)
            .setPosition(x1 / pw)
            .setPositionAnchor(Cue.ANCHOR_TYPE_START)
            .setLine(y1 / ph, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .setSize(bmpW / pw)
            .setBitmapHeight(bmpH / ph)
            .build()

        return cue to durationUs
    }

    private fun decodeField(
        data: ByteArray,
        startPos: Int,
        endPos: Int,
        pixels: IntArray,
        width: Int,
        height: Int,
        startLine: Int,
        argbPalette: IntArray,
    ) {
        val reader = NibbleReader(data, startPos, endPos)
        var y = startLine
        while (y < height && reader.hasMore()) {
            var x = 0
            while (x < width && reader.hasMore()) {
                val n0 = reader.nextNibble() ?: break
                val code = if (n0 >= 0x4) {
                    n0
                } else {
                    val n1 = reader.nextNibble() ?: break
                    val v8 = (n0 shl 4) or n1
                    if (v8 >= 0x10) {
                        v8
                    } else {
                        val n2 = reader.nextNibble() ?: break
                        val v12 = (v8 shl 4) or n2
                        if (v12 >= 0x040) {
                            v12
                        } else {
                            val n3 = reader.nextNibble() ?: break
                            (v12 shl 4) or n3
                        }
                    }
                }
                val color = argbPalette[code and 0x03]
                val rawRun = code ushr 2
                val run = if (rawRun == 0) width - x else rawRun.coerceAtMost(width - x)
                val rowBase = y * width
                for (dx in 0 until run) {
                    pixels[rowBase + x + dx] = color
                }
                x += run
            }
            reader.alignToByte()
            y += 2
        }
    }

    private class NibbleReader(
        private val data: ByteArray,
        private var bytePos: Int,
        private val endPos: Int,
    ) {
        private var highNibbleNext = true

        fun hasMore(): Boolean = bytePos < endPos

        fun nextNibble(): Int? {
            if (bytePos >= endPos) return null
            val b = data[bytePos].toInt() and 0xFF
            return if (highNibbleNext) {
                highNibbleNext = false
                (b ushr 4) and 0x0F
            } else {
                highNibbleNext = true
                bytePos++
                b and 0x0F
            }
        }

        fun alignToByte() {
            if (!highNibbleNext) {
                highNibbleNext = true
                bytePos++
            }
        }
    }

    private fun readU16(data: ByteArray, pos: Int): Int {
        return ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
    }
}
