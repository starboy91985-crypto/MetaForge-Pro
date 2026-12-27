package com.starboyzind.metaforgepro.metadata

import android.net.Uri

enum class MediaType {
    PHOTO,
    VIDEO
}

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
    val mediaType: MediaType = MediaType.PHOTO,
    val durationMs: Long = 0L,
    val hasGps: Boolean = false,
    val hasAiTags: Boolean = false,
    val cameraModel: String = "",
    val isHeavyMetadata: Boolean = false,
    val isEdited: Boolean = false,
    val editToolSummary: String = ""
)

enum class GalleryFilter {
    ALL, PHOTOS, VIDEOS, EDITED, HAS_GPS, HAS_AI_TAGS, JPG, PNG, WEBP, RAW, HEAVY_META
}

enum class EditStatus {
    ORIGINAL_CAPTURE,
    EDITED_OR_REENCODED,
    AI_GENERATED
}

data class XmpHistoryStep(
    val action: String,
    val softwareAgent: String,
    val timestamp: String,
    val changed: String
)

data class EditProvenanceReport(
    val status: EditStatus,
    val detectedTool: String,
    val platformOrigin: String,
    val confidence: String,
    val signals: List<String>,
    val xmpHistorySteps: List<XmpHistoryStep> = emptyList()
)

data class VideoMetadataInfo(
    val durationMs: Long = 0L,
    val durationFormatted: String = "00:00",
    val videoCodec: String = "—",
    val audioCodec: String = "—",
    val bitrateFormatted: String = "—",
    val frameRate: String = "—",
    val rotation: Int = 0,
    val audioSampleRate: String = "—",
    val audioChannels: String = "—",
    val encoderTool: String = "",
    val captureDate: String = "",
    val locationRaw: String = "",
    val containerBrand: String = "—",
    val atomTags: Map<String, String> = emptyMap()
)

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
    val source: String,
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
    val aiFindings: List<AiTagFinding>,
    val videoInfo: VideoMetadataInfo? = null,
    val editProvenance: EditProvenanceReport? = null
)

data class PngTextChunk(
    val chunkType: String,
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
