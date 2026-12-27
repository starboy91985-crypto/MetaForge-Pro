package com.starboyzind.metaforgepro.metadata

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Extracts deep video & audio telemetry via MediaMetadataRetriever + MediaExtractor,
 * plus pure-Kotlin ISO BMFF (MP4 / MOV / 3GP) box parsing for ftyp, udta, meta/ilst,
 * encoder tags (©too, ©swr, Lavf, HandBrake), GPS (©xyz), and embedded XMP/C2PA boxes.
 */
object VideoMetadataParser {

    data class ParsedVideoAtoms(
        val majorBrand: String = "—",
        val atoms: Map<String, String> = emptyMap(),
        val xmpXml: String? = null,
        val c2paBoxes: List<JpegC2paBox> = emptyList()
    )

    fun extractVideoInfo(
        context: Context,
        uri: Uri,
        rawBytesHeader: ByteArray? = null
    ): Pair<VideoMetadataInfo, ParsedVideoAtoms> {
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var bitrate = 0L
        var rotation = 0
        var captureDate = ""
        var locationRaw = ""
        var videoMime = ""
        var audioMime = ""
        var fps = "—"
        var sampleRate = "—"
        var channels = "—"
        var encoderMeta = ""

        runCatching {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            captureDate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE).orEmpty()
            locationRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION).orEmpty()
            encoderMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER).orEmpty()
            val frameRateMeta = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
            } else null
            if (!frameRateMeta.isNullOrBlank()) {
                fps = "$frameRateMeta fps"
            }
        }
        runCatching { retriever.release() }

        val extractor = MediaExtractor()
        runCatching {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && videoMime.isEmpty()) {
                    videoMime = friendlyCodecName(mime)
                    if (fps == "—" && fmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = "${fmt.getInteger(MediaFormat.KEY_FRAME_RATE)} fps"
                    }
                } else if (mime.startsWith("audio/") && audioMime.isEmpty()) {
                    audioMime = friendlyCodecName(mime)
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = "${fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)} Hz"
                    }
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        val ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        channels = if (ch == 1) "Mono (1ch)" else if (ch == 2) "Stereo (2ch)" else "${ch}ch"
                    }
                }
            }
        }
        runCatching { extractor.release() }

        val parsedAtoms = if (rawBytesHeader != null) {
            parseMp4Atoms(rawBytesHeader)
        } else {
            ParsedVideoAtoms()
        }

        val encoderTool = parsedAtoms.atoms["Encoder / Tool"]
            ?: parsedAtoms.atoms["Software"]
            ?: parsedAtoms.atoms["Handler"]
            ?: encoderMeta

        val info = VideoMetadataInfo(
            durationMs = durationMs,
            durationFormatted = formatDuration(durationMs),
            videoCodec = videoMime.ifBlank { "—" },
            audioCodec = audioMime.ifBlank { "None" },
            bitrateFormatted = if (bitrate > 0) "${bitrate / 1000} kbps" else "—",
            frameRate = fps,
            rotation = rotation,
            audioSampleRate = sampleRate,
            audioChannels = channels,
            encoderTool = encoderTool,
            captureDate = captureDate.ifBlank { parsedAtoms.atoms["Creation Date"].orEmpty() },
            locationRaw = locationRaw.ifBlank { parsedAtoms.atoms["GPS Coordinates"].orEmpty() },
            containerBrand = parsedAtoms.majorBrand,
            atomTags = parsedAtoms.atoms
        )
        return info to parsedAtoms
    }

    fun extractVideoFrame(context: Context, uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun parseMp4Atoms(bytes: ByteArray): ParsedVideoAtoms {
        if (bytes.size < 12) return ParsedVideoAtoms()
        val atoms = linkedMapOf<String, String>()
        var majorBrand = "—"
        var xmpXml: String? = null
        val c2pa = mutableListOf<JpegC2paBox>()

        fun walkBoxes(start: Int, end: Int, depth: Int) {
            if (depth > 8) return
            var pos = start
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
            while (pos + 8 <= end) {
                val size32 = buf.getInt(pos).toLong() and 0xFFFFFFFFL
                val type = String(bytes, pos + 4, 4, StandardCharsets.ISO_8859_1)
                var headerLen = 8
                val boxSize = when {
                    size32 == 1L && pos + 16 <= end -> {
                        headerLen = 16
                        buf.getLong(pos + 8)
                    }
                    size32 == 0L -> (end - pos).toLong()
                    else -> size32
                }
                if (boxSize < headerLen || pos + boxSize > end) break
                val boxEnd = (pos + boxSize).toInt()
                val payloadStart = pos + headerLen
                val payloadLen = boxEnd - payloadStart

                when (type) {
                    "ftyp" -> if (payloadLen >= 4) {
                        majorBrand = String(bytes, payloadStart, 4, StandardCharsets.US_ASCII).trim()
                        atoms["Container Brand"] = majorBrand
                    }
                    "moov", "udta", "trak", "mdia", "minf", "stbl", "ilst" -> {
                        walkBoxes(payloadStart, boxEnd, depth + 1)
                    }
                    "meta" -> {
                        // FullBox (4 bytes version/flags) before child boxes in MP4, or direct in QuickTime
                        val childStart = if (payloadLen >= 4 && bytes[payloadStart] == 0.toByte() &&
                            bytes[payloadStart + 1] == 0.toByte()
                        ) payloadStart + 4 else payloadStart
                        walkBoxes(childStart, boxEnd, depth + 1)
                    }
                    "hdlr" -> if (payloadLen >= 24) {
                        val name = extractPrintable(bytes, payloadStart + 24, payloadLen - 24)
                        if (name.isNotBlank() && !name.equals("VideoHandler", true) && !name.equals("SoundHandler", true)) {
                            atoms["Handler"] = name
                        }
                    }
                    "XMP_" -> {
                        xmpXml = String(bytes, payloadStart, payloadLen, StandardCharsets.UTF_8).trimEnd('\u0000')
                    }
                    "jumb", "c2pa" -> {
                        c2pa.add(
                            JpegC2paBox(
                                boxType = "MP4/$type",
                                offset = pos,
                                length = boxSize.toInt(),
                                preview = extractPrintable(bytes, payloadStart, minOf(payloadLen, 96))
                            )
                        )
                    }
                    "uuid" -> if (payloadLen > 16) {
                        val preview = extractPrintable(bytes, payloadStart + 16, minOf(payloadLen - 16, 120))
                        if (preview.contains("xmp", true) || preview.contains("<x:xmpmeta", true)) {
                            xmpXml = String(bytes, payloadStart + 16, payloadLen - 16, StandardCharsets.UTF_8)
                        } else if (preview.contains("c2pa", true) || preview.contains("jumb", true)) {
                            c2pa.add(JpegC2paBox("MP4/uuid-c2pa", pos, boxSize.toInt(), preview))
                        }
                    }
                    else -> {
                        val label = friendlyAtomName(type)
                        if (label != null && payloadLen in 2..2048) {
                            val text = extractAtomText(bytes, payloadStart, payloadLen)
                            if (text.isNotBlank()) atoms[label] = text
                        }
                    }
                }
                pos = boxEnd
            }
        }

        walkBoxes(0, bytes.size, 0)
        return ParsedVideoAtoms(majorBrand, atoms, xmpXml, c2pa)
    }

    private fun friendlyAtomName(type: String): String? = when (type) {
        "\u00A9too" -> "Encoder / Tool"
        "\u00A9swr" -> "Software"
        "\u00A9mak" -> "Camera Make"
        "\u00A9mod" -> "Camera Model"
        "\u00A9day" -> "Creation Date"
        "\u00A9xyz" -> "GPS Coordinates"
        "\u00A9cmt" -> "Comment"
        "\u00A9ART" -> "Artist"
        "\u00A9cpy" -> "Copyright"
        else -> null
    }

    private fun extractAtomText(bytes: ByteArray, start: Int, len: Int): String {
        // Check if it contains an iTunes 'data' sub-atom
        if (len >= 16 && bytes[start + 4] == 'd'.code.toByte() && bytes[start + 5] == 'a'.code.toByte() &&
            bytes[start + 6] == 't'.code.toByte() && bytes[start + 7] == 'a'.code.toByte()
        ) {
            return extractPrintable(bytes, start + 16, len - 16)
        }
        return extractPrintable(bytes, start, len)
    }

    private fun extractPrintable(bytes: ByteArray, start: Int, len: Int): String {
        val sb = StringBuilder()
        val end = (start + len).coerceAtMost(bytes.size)
        for (i in start until end) {
            val c = bytes[i].toInt() and 0xFF
            if (c in 32..126) sb.append(c.toChar()) else if (c == 0) sb.append(' ')
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun friendlyCodecName(mime: String): String = when (mime.lowercase(Locale.US)) {
        "video/avc" -> "H.264 (AVC)"
        "video/hevc" -> "H.265 (HEVC)"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/av01" -> "AV1"
        "video/mp4v-es" -> "MPEG-4"
        "audio/mp4a-latm" -> "AAC"
        "audio/opus" -> "Opus"
        "audio/mpeg" -> "MP3"
        else -> mime
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSec = ms / 1000L
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hrs > 0) "%d:%02d:%02d".format(Locale.US, hrs, mins, secs)
        else "%02d:%02d".format(Locale.US, mins, secs)
    }
}
