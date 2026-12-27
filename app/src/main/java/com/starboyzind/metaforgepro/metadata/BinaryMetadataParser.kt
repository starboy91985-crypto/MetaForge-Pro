package com.starboyzind.metaforgepro.metadata

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.Inflater

/**
 * Pure-Kotlin binary parser and surgical stripper for:
 * - PNG tEXt / iTXt / zTXt chunks
 * - JPEG APP1 XMP packets
 * - JPEG APP13 IPTC IIM (Photoshop 3.0 8BIM 0x0404)
 * - JPEG APP11 JUMBF / C2PA Content Credentials boxes
 * - WebP RIFF XMP / EXIF chunks
 */
object BinaryMetadataParser {

    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    private const val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000"
    private const val PHOTOSHOP_HEADER = "Photoshop 3.0\u0000"

    data class ParsedBinaryMetadata(
        val xmpXml: String? = null,
        val iptcTags: Map<String, String> = emptyMap(),
        val pngTextChunks: List<PngTextChunk> = emptyList(),
        val c2paBoxes: List<JpegC2paBox> = emptyList(),
        val hasEmbeddedThumbnail: Boolean = false
    )

    fun parse(bytes: ByteArray): ParsedBinaryMetadata {
        if (bytes.size < 12) return ParsedBinaryMetadata()
        return when {
            isPng(bytes) -> parsePng(bytes)
            isJpeg(bytes) -> parseJpeg(bytes)
            isWebP(bytes) -> parseWebP(bytes)
            else -> ParsedBinaryMetadata()
        }
    }

    fun isPng(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        for (i in 0 until 8) {
            if (bytes[i] != PNG_SIGNATURE[i]) return false
        }
        return true
    }

    fun isJpeg(bytes: ByteArray): Boolean {
        return bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
    }

    fun isWebP(bytes: ByteArray): Boolean {
        return bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
    }

    private fun parsePng(bytes: ByteArray): ParsedBinaryMetadata {
        val textChunks = mutableListOf<PngTextChunk>()
        var xmpXml: String? = null
        var offset = 8
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)

        while (offset + 12 <= bytes.size) {
            val length = buf.getInt(offset)
            if (length < 0 || offset + 12 + length > bytes.size) break
            val type = String(bytes, offset + 4, 4, StandardCharsets.US_ASCII)
            val dataStart = offset + 8
            val dataEnd = dataStart + length

            when (type) {
                "tEXt" -> {
                    val chunk = parsePngText(bytes, dataStart, dataEnd)
                    if (chunk != null) {
                        textChunks.add(chunk)
                        if (chunk.keyword.equals("XML:com.adobe.xmp", ignoreCase = true)) {
                            xmpXml = chunk.text
                        }
                    }
                }
                "zTXt" -> {
                    val chunk = parsePngZtxt(bytes, dataStart, dataEnd)
                    if (chunk != null) {
                        textChunks.add(chunk)
                        if (chunk.keyword.equals("XML:com.adobe.xmp", ignoreCase = true)) {
                            xmpXml = chunk.text
                        }
                    }
                }
                "iTXt" -> {
                    val chunk = parsePngItxt(bytes, dataStart, dataEnd)
                    if (chunk != null) {
                        textChunks.add(chunk)
                        if (chunk.keyword.equals("XML:com.adobe.xmp", ignoreCase = true)) {
                            xmpXml = chunk.text
                        }
                    }
                }
                "IEND" -> break
            }
            offset += 12 + length
        }
        return ParsedBinaryMetadata(
            xmpXml = xmpXml,
            pngTextChunks = textChunks
        )
    }

    private fun parsePngText(bytes: ByteArray, start: Int, end: Int): PngTextChunk? {
        val nul = indexOfByte(bytes, 0, start, end)
        if (nul < 0) return null
        val keyword = String(bytes, start, nul - start, StandardCharsets.ISO_8859_1)
        val text = String(bytes, nul + 1, end - (nul + 1), StandardCharsets.ISO_8859_1)
        return PngTextChunk("tEXt", keyword, text)
    }

    private fun parsePngZtxt(bytes: ByteArray, start: Int, end: Int): PngTextChunk? {
        val nul = indexOfByte(bytes, 0, start, end)
        if (nul < 0 || nul + 2 > end) return null
        val keyword = String(bytes, start, nul - start, StandardCharsets.ISO_8859_1)
        val compMethod = bytes[nul + 1].toInt()
        if (compMethod != 0) return null
        val text = inflateBytes(bytes, nul + 2, end - (nul + 2))
            ?.toString(StandardCharsets.ISO_8859_1) ?: return null
        return PngTextChunk("zTXt", keyword, text)
    }

    private fun parsePngItxt(bytes: ByteArray, start: Int, end: Int): PngTextChunk? {
        val nul1 = indexOfByte(bytes, 0, start, end)
        if (nul1 < 0 || nul1 + 3 > end) return null
        val keyword = String(bytes, start, nul1 - start, StandardCharsets.UTF_8)
        val compFlag = bytes[nul1 + 1].toInt()
        val compMethod = bytes[nul1 + 2].toInt()
        val nul2 = indexOfByte(bytes, 0, nul1 + 3, end)
        if (nul2 < 0) return null
        val nul3 = indexOfByte(bytes, 0, nul2 + 1, end)
        if (nul3 < 0 || nul3 + 1 > end) return null
        val textOffset = nul3 + 1
        val textLen = end - textOffset
        val text = if (compFlag == 1 && compMethod == 0) {
            inflateBytes(bytes, textOffset, textLen)?.toString(StandardCharsets.UTF_8) ?: ""
        } else {
            String(bytes, textOffset, textLen, StandardCharsets.UTF_8)
        }
        return PngTextChunk("iTXt", keyword, text)
    }

    private fun parseJpeg(bytes: ByteArray): ParsedBinaryMetadata {
        var xmpXml: String? = null
        val iptcMap = linkedMapOf<String, String>()
        val c2paBoxes = mutableListOf<JpegC2paBox>()
        var hasThumb = false

        var offset = 2
        while (offset + 4 <= bytes.size) {
            if (bytes[offset] != 0xFF.toByte()) {
                offset++
                continue
            }
            val marker = bytes[offset + 1].toInt() and 0xFF
            if (marker == 0xD9 || marker == 0xDA) break // EOI or SOS
            if (marker == 0x00 || marker in 0xD0..0xD7 || marker == 0x01) {
                offset += 2
                continue
            }
            val segLen = ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                (bytes[offset + 3].toInt() and 0xFF)
            if (segLen < 2 || offset + 2 + segLen > bytes.size) break
            val payloadStart = offset + 4
            val payloadLen = segLen - 2

            when (marker) {
                0xE1 -> { // APP1 (EXIF or XMP)
                    val headerBytes = XMP_HEADER.toByteArray(StandardCharsets.US_ASCII)
                    if (payloadLen > headerBytes.size &&
                        matchesPrefix(bytes, payloadStart, headerBytes)
                    ) {
                        xmpXml = String(
                            bytes,
                            payloadStart + headerBytes.size,
                            payloadLen - headerBytes.size,
                            StandardCharsets.UTF_8
                        ).trimEnd('\u0000')
                    } else if (payloadLen > 6 && matchesAscii(bytes, payloadStart, "Exif")) {
                        // Quick check for embedded IFD1 thumbnail JPEG SOI inside EXIF
                        if (containsJpegSoi(bytes, payloadStart + 6, payloadStart + payloadLen)) {
                            hasThumb = true
                        }
                    }
                }
                0xED -> { // APP13 (IPTC / Photoshop 3.0)
                    val psHeader = PHOTOSHOP_HEADER.toByteArray(StandardCharsets.US_ASCII)
                    if (payloadLen > psHeader.size &&
                        matchesPrefix(bytes, payloadStart, psHeader)
                    ) {
                        parsePhotoshopIrb(
                            bytes,
                            payloadStart + psHeader.size,
                            payloadStart + payloadLen,
                            iptcMap
                        )
                    }
                }
                0xEB -> { // APP11 (JUMBF / C2PA)
                    val asciiPreview = extractPrintableAscii(bytes, payloadStart, minOf(payloadLen, 96))
                    if (asciiPreview.contains("c2pa", ignoreCase = true) ||
                        asciiPreview.contains("jumb", ignoreCase = true) ||
                        asciiPreview.contains("c2ma", ignoreCase = true)
                    ) {
                        c2paBoxes.add(
                            JpegC2paBox(
                                boxType = "APP11/JUMBF",
                                offset = offset,
                                length = segLen + 2,
                                preview = asciiPreview
                            )
                        )
                    }
                }
            }
            offset += 2 + segLen
        }

        return ParsedBinaryMetadata(
            xmpXml = xmpXml,
            iptcTags = iptcMap,
            c2paBoxes = c2paBoxes,
            hasEmbeddedThumbnail = hasThumb
        )
    }

    private fun parsePhotoshopIrb(
        bytes: ByteArray,
        start: Int,
        end: Int,
        out: MutableMap<String, String>
    ) {
        var pos = start
        while (pos + 12 <= end) {
            if (!matchesAscii(bytes, pos, "8BIM")) break
            val resourceId = ((bytes[pos + 4].toInt() and 0xFF) shl 8) or
                (bytes[pos + 5].toInt() and 0xFF)
            val nameLen = bytes[pos + 6].toInt() and 0xFF
            val paddedNameLen = if ((nameLen + 1) % 2 == 0) nameLen + 1 else nameLen + 2
            val sizePos = pos + 6 + paddedNameLen
            if (sizePos + 4 > end) break
            val dataSize = ByteBuffer.wrap(bytes, sizePos, 4).order(ByteOrder.BIG_ENDIAN).int
            val dataStart = sizePos + 4
            if (dataSize < 0 || dataStart + dataSize > end) break

            if (resourceId == 0x0404) {
                parseIptcIim(bytes, dataStart, dataStart + dataSize, out)
            }
            val paddedDataSize = if (dataSize % 2 == 0) dataSize else dataSize + 1
            pos = dataStart + paddedDataSize
        }
    }

    private fun parseIptcIim(
        bytes: ByteArray,
        start: Int,
        end: Int,
        out: MutableMap<String, String>
    ) {
        var pos = start
        while (pos + 5 <= end) {
            if (bytes[pos] != 0x1C.toByte()) {
                pos++
                continue
            }
            val record = bytes[pos + 1].toInt() and 0xFF
            val dataset = bytes[pos + 2].toInt() and 0xFF
            val len = ((bytes[pos + 3].toInt() and 0xFF) shl 8) or (bytes[pos + 4].toInt() and 0xFF)
            pos += 5
            if (pos + len > end) break
            if (record == 2) {
                val label = iptcDatasetName(dataset)
                val value = String(bytes, pos, len, StandardCharsets.UTF_8).trim()
                if (value.isNotEmpty()) {
                    val existing = out[label]
                    out[label] = if (existing == null) value else "$existing, $value"
                }
            }
            pos += len
        }
    }

    private fun iptcDatasetName(dataset: Int): String = when (dataset) {
        5 -> "ObjectName"
        25 -> "Keywords"
        55 -> "DateCreated"
        60 -> "TimeCreated"
        62 -> "DigitalCreationDate"
        80 -> "By-line (Artist)"
        85 -> "By-lineTitle"
        90 -> "City"
        95 -> "Province/State"
        100 -> "CountryCode"
        101 -> "Country"
        105 -> "Headline"
        110 -> "Credit"
        115 -> "Source"
        116 -> "CopyrightNotice"
        120 -> "Caption/Abstract"
        else -> "IPTC_2:$dataset"
    }

    private fun parseWebP(bytes: ByteArray): ParsedBinaryMetadata {
        var xmpXml: String? = null
        var offset = 12
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (offset + 8 <= bytes.size) {
            val fourCc = String(bytes, offset, 4, StandardCharsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            if (chunkSize < 0 || offset + 8 + chunkSize > bytes.size) break
            if (fourCc == "XMP ") {
                xmpXml = String(bytes, offset + 8, chunkSize, StandardCharsets.UTF_8).trimEnd('\u0000')
            }
            val padded = if (chunkSize % 2 == 0) chunkSize else chunkSize + 1
            offset += 8 + padded
        }
        return ParsedBinaryMetadata(xmpXml = xmpXml)
    }

    /**
     * Surgically strips AI / software / C2PA / PNG text metadata while keeping camera EXIF & pixels intact.
     */
    fun stripAiAndSoftwareChunksOnly(bytes: ByteArray): ByteArray {
        return when {
            isPng(bytes) -> stripPngTextChunks(bytes)
            isJpeg(bytes) -> stripJpegAiAndXmpSegments(bytes)
            isWebP(bytes) -> stripWebPXmpChunk(bytes)
            else -> bytes
        }
    }

    private fun stripPngTextChunks(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        out.write(bytes, 0, 8) // PNG signature
        var offset = 8
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        while (offset + 12 <= bytes.size) {
            val length = buf.getInt(offset)
            if (length < 0 || offset + 12 + length > bytes.size) break
            val type = String(bytes, offset + 4, 4, StandardCharsets.US_ASCII)
            val totalChunkLen = 12 + length
            if (type != "tEXt" && type != "iTXt" && type != "zTXt") {
                out.write(bytes, offset, totalChunkLen)
            }
            if (type == "IEND") break
            offset += totalChunkLen
        }
        return out.toByteArray()
    }

    private fun stripJpegAiAndXmpSegments(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        out.write(bytes, 0, 2) // SOI
        var offset = 2
        val xmpHeaderBytes = XMP_HEADER.toByteArray(StandardCharsets.US_ASCII)

        while (offset + 2 <= bytes.size) {
            if (bytes[offset] != 0xFF.toByte()) {
                out.write(bytes, offset, bytes.size - offset)
                break
            }
            val marker = bytes[offset + 1].toInt() and 0xFF
            if (marker == 0xDA || marker == 0xD9) {
                // Copy SOS + entropy-coded image data + EOI untouched
                out.write(bytes, offset, bytes.size - offset)
                break
            }
            if (marker == 0x00 || marker in 0xD0..0xD7 || marker == 0x01) {
                out.write(bytes, offset, 2)
                offset += 2
                continue
            }
            if (offset + 4 > bytes.size) break
            val segLen = ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                (bytes[offset + 3].toInt() and 0xFF)
            if (segLen < 2 || offset + 2 + segLen > bytes.size) {
                out.write(bytes, offset, bytes.size - offset)
                break
            }
            val payloadStart = offset + 4
            val payloadLen = segLen - 2

            val shouldDrop = when (marker) {
                0xEB -> true // Drop APP11 JUMBF/C2PA
                0xE1 -> payloadLen > xmpHeaderBytes.size &&
                    matchesPrefix(bytes, payloadStart, xmpHeaderBytes) // Drop XMP packet (keep Exif APP1)
                else -> false
            }

            if (!shouldDrop) {
                out.write(bytes, offset, 2 + segLen)
            }
            offset += 2 + segLen
        }
        return out.toByteArray()
    }

    private fun stripWebPXmpChunk(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        out.write(bytes, 0, 12) // RIFF + size + WEBP (we'll patch size)
        var offset = 12
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (offset + 8 <= bytes.size) {
            val fourCc = String(bytes, offset, 4, StandardCharsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            if (chunkSize < 0 || offset + 8 + chunkSize > bytes.size) break
            val padded = if (chunkSize % 2 == 0) chunkSize else chunkSize + 1
            if (fourCc != "XMP ") {
                out.write(bytes, offset, 8 + padded)
            }
            offset += 8 + padded
        }
        val result = out.toByteArray()
        val newSize = result.size - 8
        ByteBuffer.wrap(result, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(newSize)
        return result
    }

    fun buildPngTextChunk(keyword: String, text: String): ByteArray {
        val kwBytes = keyword.toByteArray(StandardCharsets.ISO_8859_1)
        val txtBytes = text.toByteArray(StandardCharsets.ISO_8859_1)
        val dataLen = kwBytes.size + 1 + txtBytes.size
        val out = ByteArrayOutputStream(12 + dataLen)
        val header = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(dataLen).array()
        val type = "tEXt".toByteArray(StandardCharsets.US_ASCII)
        out.write(header)
        out.write(type)
        out.write(kwBytes)
        out.write(0)
        out.write(txtBytes)
        val crc = CRC32().apply {
            update(type)
            update(kwBytes)
            update(0)
            update(txtBytes)
        }.value.toInt()
        out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc).array())
        return out.toByteArray()
    }

    private fun indexOfByte(bytes: ByteArray, target: Byte, start: Int, end: Int): Int {
        for (i in start until end) {
            if (bytes[i] == target) return i
        }
        return -1
    }

    private fun inflateBytes(bytes: ByteArray, offset: Int, length: Int): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(bytes, offset, length)
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput()) break
                } else {
                    out.write(buffer, 0, count)
                }
            }
            inflater.end()
            out.toByteArray()
        }.getOrNull()
    }

    private fun matchesPrefix(bytes: ByteArray, offset: Int, prefix: ByteArray): Boolean {
        if (offset + prefix.size > bytes.size) return false
        for (i in prefix.indices) {
            if (bytes[offset + i] != prefix[i]) return false
        }
        return true
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, ascii: String): Boolean {
        return matchesPrefix(bytes, offset, ascii.toByteArray(StandardCharsets.US_ASCII))
    }

    private fun containsJpegSoi(bytes: ByteArray, start: Int, end: Int): Boolean {
        for (i in start until end - 1) {
            if (bytes[i] == 0xFF.toByte() && bytes[i + 1] == 0xD8.toByte()) return true
        }
        return false
    }

    private fun extractPrintableAscii(bytes: ByteArray, start: Int, len: Int): String {
        val sb = StringBuilder()
        val end = (start + len).coerceAtMost(bytes.size)
        for (i in start until end) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 32..126) sb.append(b.toChar()) else sb.append(' ')
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }
}
