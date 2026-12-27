package com.starboyzind.metaforgepro.metadata

import android.net.Uri

data class GalleryPhoto(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val folderName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateTakenMs: Long,
    val hasGps: Boolean = false,
    val hasAiTags: Boolean = false,
    val cameraModel: String = "",
    val isHeavyMetadata: Boolean = false
)

enum class GalleryFilter {
    ALL, HAS_GPS, HAS_AI_TAGS, JPG, PNG, WEBP, RAW, HEAVY_META
}

data class EditableMetadata(
    // Camera & Exposure
    val make: String = "",
    val model: String = "",
    val lensModel: String = "",
    val focalLength: String = "",
    val fNumber: String = "",
    val exposureTime: String = "",
    val iso: String = "",
    val flash: String = "",
    val whiteBalance: String = "",
    val meteringMode: String = "",
    // Date & Time
    val dateTimeOriginal: String = "",
    val dateTimeDigitized: String = "",
    val subSecTime: String = "",
    val offsetTimeOriginal: String = "",
    // GPS & Location
    val latitude: String = "",
    val longitude: String = "",
    val altitude: String = "",
    val gpsTimestamp: String = "",
    val resolvedPlaceName: String = "",
    // Author & Rights
    val artist: String = "",
    val copyright: String = "",
    val software: String = "",
    val userComment: String = "",
    val imageDescription: String = "",
    val orientation: String = "1"
)

data class ForensicsReport(
    val width: Int = 0,
    val height: Int = 0,
    val megapixels: String = "",
    val aspectRatio: String = "",
    val colorSpace: String = "sRGB",
    val fileSizeFormatted: String = "",
    val mimeType: String = "",
    val sha256: String = "",
    val redHistogram: IntArray = IntArray(64),
    val greenHistogram: IntArray = IntArray(64),
    val blueHistogram: IntArray = IntArray(64),
    val dominantHexColors: List<String> = emptyList()
)

data class AiTagFinding(
    val source: String, // e.g., "XMP", "PNG iTXt", "C2PA JUMBF", "EXIF Software", "IPTC"
    val fieldName: String,
    val rawValue: String,
    val severity: AiFindingSeverity = AiFindingSeverity.AI_MARKER
)

enum class AiFindingSeverity {
    AI_MARKER,
    PROVENANCE_C2PA,
    SOFTWARE_EDIT
}

data class FullPhotoInspection(
    val photo: GalleryPhoto,
    val original: EditableMetadata,
    val forensics: ForensicsReport,
    val xmpRawXml: String?,
    val iptcTags: Map<String, String>,
    val pngTextChunks: List<PngTextChunk>,
    val c2paBoxes: List<JpegC2paBox>,
    val aiFindings: List<AiTagFinding>
)

data class PngTextChunk(
    val chunkType: String, // tEXt, iTXt, zTXt
    val keyword: String,
    val text: String
)

data class JpegC2paBox(
    val boxType: String,
    val offset: Int,
    val length: Int,
    val preview: String
)

data class MetadataDiffItem(
    val fieldLabel: String,
    val beforeValue: String,
    val afterValue: String
)
