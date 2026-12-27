package com.starboyzind.metaforgepro

import com.starboyzind.metaforgepro.metadata.AiTagScanner
import com.starboyzind.metaforgepro.metadata.BinaryMetadataParser
import com.starboyzind.metaforgepro.metadata.EditProvenanceDetector
import com.starboyzind.metaforgepro.metadata.EditStatus
import com.starboyzind.metaforgepro.metadata.EditableMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32

class BinaryMetadataParserTest {

    @Test
    fun `parses and strips PNG tEXt prompt chunk cleanly`() {
        val out = ByteArrayOutputStream()
        // PNG signature
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        // Minimal IHDR (13 bytes)
        out.write(buildChunk("IHDR", ByteArray(13)))
        // AI prompt tEXt chunk
        out.write(BinaryMetadataParser.buildPngTextChunk("parameters", "masterpiece, cinematic lighting, Steps: 30, Sampler: DPM++ 2M"))
        // IEND
        out.write(buildChunk("IEND", ByteArray(0)))

        val pngBytes = out.toByteArray()
        val parsed = BinaryMetadataParser.parse(pngBytes)
        assertEquals(1, parsed.pngTextChunks.size)
        assertEquals("parameters", parsed.pngTextChunks[0].keyword)

        val findings = AiTagScanner.scan(EditableMetadata(), parsed)
        assertTrue(findings.any { it.source == "PNG tEXt" && it.fieldName == "parameters" })

        val stripped = BinaryMetadataParser.stripAiAndSoftwareChunksOnly(pngBytes)
        val reParsed = BinaryMetadataParser.parse(stripped)
        assertTrue(reParsed.pngTextChunks.isEmpty())
        assertTrue(BinaryMetadataParser.isPng(stripped))
    }

    @Test
    fun `parses JPEG XMP DigitalSourceType and C2PA APP11 box`() {
        val xmpPayload = "http://ns.adobe.com/xap/1.0/\u0000<x:xmpmeta><rdf:Description iptcExt:DigitalSourceType=\"http://cv.iptc.org/newscodes/digitalsourcetype/trainedAlgorithmicMedia\"/></x:xmpmeta>".toByteArray(StandardCharsets.UTF_8)
        val c2paPayload = "jumb....c2pa.manifest".toByteArray(StandardCharsets.UTF_8)

        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte())) // SOI
        out.write(buildJpegSegment(0xE1, xmpPayload))
        out.write(buildJpegSegment(0xEB, c2paPayload))
        out.write(byteArrayOf(0xFF.toByte(), 0xD9.toByte())) // EOI

        val jpegBytes = out.toByteArray()
        val parsed = BinaryMetadataParser.parse(jpegBytes)
        assertNotNull(parsed.xmpXml)
        assertEquals(1, parsed.c2paBoxes.size)

        val findings = AiTagScanner.scan(EditableMetadata(), parsed)
        assertTrue(findings.any { it.source == "XMP" && it.fieldName == "DigitalSourceType" })
        assertTrue(findings.any { it.source == "C2PA JUMBF" })

        val stripped = BinaryMetadataParser.stripAiAndSoftwareChunksOnly(jpegBytes)
        val reParsed = BinaryMetadataParser.parse(stripped)
        assertFalse(reParsed.xmpXml != null)
        assertTrue(reParsed.c2paBoxes.isEmpty())
    }

    @Test
    fun `detects edit tool and XMP history timeline`() {
        val xmp = """
            <x:xmpmeta><rdf:Description xmp:CreatorTool="Adobe Photoshop 25.0">
            <xmpMM:History><rdf:Seq>
            <rdf:li stEvt:action="created" stEvt:softwareAgent="Adobe Lightroom Classic" stEvt:when="2026-10-01T10:00:00Z"/>
            <rdf:li stEvt:action="saved" stEvt:softwareAgent="Adobe Photoshop 25.0" stEvt:when="2026-10-01T12:15:00Z"/>
            </rdf:Seq></xmpMM:History></rdf:Description></x:xmpmeta>
        """.trimIndent()
        val report = EditProvenanceDetector.analyze(
            exif = EditableMetadata(software = "Adobe Photoshop 25.0"),
            xmpXml = xmp,
            iptcTags = emptyMap(),
            pngChunks = emptyList(),
            c2paBoxes = emptyList(),
            aiFindings = emptyList(),
            videoInfo = null,
            fileName = "portrait_edit.jpg"
        )
        assertEquals(EditStatus.EDITED_OR_REENCODED, report.status)
        assertEquals("Adobe Photoshop", report.detectedTool)
        assertEquals(2, report.xmpHistorySteps.size)
    }

    private fun buildChunk(type: String, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size).array())
        val typeBytes = type.toByteArray(StandardCharsets.US_ASCII)
        out.write(typeBytes)
        out.write(data)
        val crc = CRC32().apply {
            update(typeBytes)
            update(data)
        }.value.toInt()
        out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc).array())
        return out.toByteArray()
    }

    private fun buildJpegSegment(markerLow: Int, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0xFF)
        out.write(markerLow)
        val segLen = payload.size + 2
        out.write((segLen shr 8) and 0xFF)
        out.write(segLen and 0xFF)
        out.write(payload)
        return out.toByteArray()
    }
}
