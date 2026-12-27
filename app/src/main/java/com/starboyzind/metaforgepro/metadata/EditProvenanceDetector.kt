package com.starboyzind.metaforgepro.metadata

/**
 * Analyzes EXIF, XMP, xmpMM:History, IPTC, PNG chunks, and MP4/MOV atoms to determine:
 * - Whether the media is an original camera capture, edited/re-encoded, or AI-generated
 * - Exact editing tool/app used (Photoshop, Lightroom, CapCut, VN, Snapseed, PicsArt, FFmpeg, etc.)
 * - Platform / origin (Desktop, Mobile App, Web/Cloud, Messaging compression)
 * - Step-by-step XMP Edit History timeline (xmpMM:History)
 */
object EditProvenanceDetector {

    private data class ToolSignature(
        val pattern: String,
        val displayName: String,
        val platform: String,
        val isAi: Boolean = false
    )

    private val TOOL_SIGNATURES = listOf(
        // AI Generators
        ToolSignature("midjourney", "Midjourney", "Cloud AI Generator", isAi = true),
        ToolSignature("stable diffusion", "Stable Diffusion", "AI Diffusion Pipeline", isAi = true),
        ToolSignature("automatic1111", "Automatic1111 WebUI", "Local AI WebUI", isAi = true),
        ToolSignature("comfyui", "ComfyUI", "Node-based AI Pipeline", isAi = true),
        ToolSignature("dall-e", "OpenAI DALL·E", "Cloud AI Generator", isAi = true),
        ToolSignature("firefly", "Adobe Firefly", "Adobe Cloud AI", isAi = true),
        ToolSignature("imagen", "Google Imagen", "Cloud AI Generator", isAi = true),
        ToolSignature("gemini", "Google Gemini", "Cloud AI Generator", isAi = true),
        ToolSignature("flux", "Black Forest Labs FLUX", "AI Diffusion Pipeline", isAi = true),
        ToolSignature("leonardo", "Leonardo.ai", "Cloud AI Generator", isAi = true),
        ToolSignature("novelai", "NovelAI", "Cloud AI Generator", isAi = true),
        // Photo Editors
        ToolSignature("photoshop", "Adobe Photoshop", "Desktop / iPad Studio"),
        ToolSignature("lightroom", "Adobe Lightroom", "Desktop / Mobile RAW Studio"),
        ToolSignature("camera raw", "Adobe Camera Raw", "Desktop Studio"),
        ToolSignature("snapseed", "Google Snapseed", "Mobile App (Android / iOS)"),
        ToolSignature("picsart", "PicsArt", "Mobile / Web Editor"),
        ToolSignature("canva", "Canva", "Web / Mobile Design Platform"),
        ToolSignature("gimp", "GIMP", "Desktop (Windows / macOS / Linux)"),
        ToolSignature("affinity", "Affinity Photo", "Desktop / iPad"),
        ToolSignature("pixelmator", "Pixelmator", "macOS / iOS"),
        ToolSignature("vsco", "VSCO", "Mobile App"),
        ToolSignature("remini", "Remini AI Enhancer", "Mobile / Cloud Enhancer"),
        ToolSignature("facetune", "Facetune", "Mobile App"),
        ToolSignature("google photos", "Google Photos Editor", "Mobile / Cloud"),
        // Video Editors & Encoders
        ToolSignature("capcut", "CapCut (ByteDance)", "Mobile / Desktop Video Editor"),
        ToolSignature("vn", "VN Video Editor", "Mobile / Desktop Video Editor"),
        ToolSignature("inshot", "InShot", "Mobile Video Editor"),
        ToolSignature("kinemaster", "KineMaster", "Mobile Video Editor"),
        ToolSignature("premiere", "Adobe Premiere Pro / Rush", "Desktop / Mobile Video"),
        ToolSignature("after effects", "Adobe After Effects", "Desktop Compositor"),
        ToolSignature("davinci", "DaVinci Resolve", "Desktop Color & NLE"),
        ToolSignature("resolve", "DaVinci Resolve", "Desktop Color & NLE"),
        ToolSignature("final cut", "Final Cut Pro", "macOS NLE"),
        ToolSignature("imovie", "Apple iMovie", "macOS / iOS"),
        ToolSignature("handbrake", "HandBrake", "Desktop Transcoder"),
        ToolSignature("lavf", "FFmpeg (libavformat)", "CLI / Server Transcoder"),
        ToolSignature("ffmpeg", "FFmpeg", "CLI / Server Transcoder"),
        // Social / Messaging re-encodes
        ToolSignature("whatsapp", "WhatsApp Media Pipeline", "Messaging App Compression"),
        ToolSignature("instagram", "Instagram", "Social Media Pipeline"),
        ToolSignature("telegram", "Telegram", "Messaging App Compression")
    )

    fun analyze(
        exif: EditableMetadata,
        xmpXml: String?,
        iptcTags: Map<String, String>,
        pngChunks: List<PngTextChunk>,
        c2paBoxes: List<JpegC2paBox>,
        aiFindings: List<AiTagFinding>,
        videoInfo: VideoMetadataInfo?,
        fileName: String
    ): EditProvenanceReport {
        val signals = mutableListOf<String>()
        val combinedCorpus = buildString {
            append(exif.software).append(' ')
            append(exif.userComment).append(' ')
            append(exif.imageDescription).append(' ')
            append(xmpXml.orEmpty()).append(' ')
            iptcTags.values.forEach { append(it).append(' ') }
            pngChunks.forEach { append(it.keyword).append(' ').append(it.text).append(' ') }
            videoInfo?.let { v ->
                append(v.encoderTool).append(' ')
                v.atomTags.values.forEach { append(it).append(' ') }
            }
            append(fileName)
        }

        if (exif.software.isNotBlank()) signals.add("EXIF Software: ${exif.software}")
        if (!videoInfo?.encoderTool.isNullOrBlank()) signals.add("Container Encoder: ${videoInfo?.encoderTool}")
        if (c2paBoxes.isNotEmpty()) signals.add("C2PA Content Credentials (${c2paBoxes.size} boxes)")
        if (pngChunks.isNotEmpty()) signals.add("PNG Text Chunks (${pngChunks.size})")

        val historySteps = parseXmpHistory(xmpXml)
        if (historySteps.isNotEmpty()) {
            signals.add("XMP Edit History (${historySteps.size} recorded steps)")
        }

        val matchedSig = TOOL_SIGNATURES.firstOrNull { sig ->
            combinedCorpus.contains(sig.pattern, ignoreCase = true)
        }

        val hasAiMarkers = aiFindings.any { it.severity == AiFindingSeverity.AI_MARKER } ||
            (matchedSig?.isAi == true)

        val status = when {
            hasAiMarkers -> EditStatus.AI_GENERATED
            matchedSig != null || historySteps.isNotEmpty() || exif.software.isNotBlank() &&
                !isFirmwareSoftware(exif.software, exif.make) -> EditStatus.EDITED_OR_REENCODED
            else -> EditStatus.ORIGINAL_CAPTURE
        }

        val detectedTool = when {
            matchedSig != null -> matchedSig.displayName
            historySteps.isNotEmpty() -> historySteps.last().softwareAgent.ifBlank { "XMP Editor" }
            !videoInfo?.encoderTool.isNullOrBlank() -> videoInfo?.encoderTool.orEmpty()
            exif.software.isNotBlank() -> exif.software
            exif.model.isNotBlank() -> "${exif.make} ${exif.model}".trim()
            else -> "Unknown / Stripped"
        }

        val platformOrigin = when {
            matchedSig != null -> matchedSig.platform
            status == EditStatus.ORIGINAL_CAPTURE && exif.model.isNotBlank() -> "On-Device Camera Hardware (${exif.make.ifBlank { "Mobile/DSLR" }})"
            videoInfo != null && videoInfo.containerBrand != "—" -> "ISO BMFF Container (${videoInfo.containerBrand})"
            else -> "Local / Unverified Origin"
        }

        val confidence = when {
            matchedSig != null || historySteps.isNotEmpty() || c2paBoxes.isNotEmpty() -> "High"
            exif.software.isNotBlank() || !videoInfo?.encoderTool.isNullOrBlank() -> "Medium"
            else -> "Heuristic"
        }

        return EditProvenanceReport(
            status = status,
            detectedTool = detectedTool,
            platformOrigin = platformOrigin,
            confidence = confidence,
            signals = signals.distinct(),
            xmpHistorySteps = historySteps
        )
    }

    private fun isFirmwareSoftware(software: String, make: String): Boolean {
        if (make.isNotBlank() && software.contains(make, ignoreCase = true)) return true
        // Common camera/phone firmware version strings
        return software.matches(Regex("""^[A-Z0-9._-]{4,20}$""")) &&
            !software.contains("lavf", true) &&
            !software.contains("gimp", true)
    }

    private fun parseXmpHistory(xmp: String?): List<XmpHistoryStep> {
        if (xmp.isNullOrBlank() || !xmp.contains("stEvt:", ignoreCase = true)) return emptyList()
        val steps = mutableListOf<XmpHistoryStep>()
        val liBlocks = Regex("""<rdf:li\b[^>]*>(.*?)</rdf:li>|<rdf:li\b([^>]*)/?>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(xmp)
        for (match in liBlocks) {
            val block = match.value
            if (!block.contains("stEvt:", ignoreCase = true)) continue
            val action = extractXmpAttrOrTag(block, "stEvt:action")
            val agent = extractXmpAttrOrTag(block, "stEvt:softwareAgent")
            val whenStr = extractXmpAttrOrTag(block, "stEvt:when")
            val changed = extractXmpAttrOrTag(block, "stEvt:changed")
            if (action.isNotBlank() || agent.isNotBlank()) {
                steps.add(XmpHistoryStep(action.ifBlank { "edited" }, agent, whenStr, changed))
            }
        }
        return steps.take(15)
    }

    private fun extractXmpAttrOrTag(block: String, key: String): String {
        val attr = Regex("""$key="([^"]+)"""").find(block)?.groupValues?.getOrNull(1)
        if (!attr.isNullOrBlank()) return attr.trim()
        val tag = Regex("""<$key>([^<]+)</$key>""").find(block)?.groupValues?.getOrNull(1)
        return tag?.trim().orEmpty()
    }
}
