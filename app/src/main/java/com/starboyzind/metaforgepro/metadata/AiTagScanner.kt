package com.starboyzind.metaforgepro.metadata

/**
 * Scans EXIF, XMP, IPTC, C2PA JUMBF, and PNG text chunks for AI generation & editing provenance markers.
 */
object AiTagScanner {

    private val AI_KEYWORDS = listOf(
        "trainedAlgorithmicMedia",
        "compositeWithTrainedAlgorithmicMedia",
        "algorithmicMedia",
        "midjourney",
        "stable diffusion",
        "stablediffusion",
        "dall-e",
        "dalle",
        "comfyui",
        "automatic1111",
        "invokeai",
        "novelai",
        "adobe firefly",
        "firefly",
        "imagen",
        "gemini",
        "flux",
        "leonardo.ai",
        "bing image creator",
        "ai generated",
        "ai-generated",
        "c2pa"
    )

    private val PNG_PROMPT_KEYS = setOf(
        "parameters",
        "prompt",
        "workflow",
        "description",
        "comment",
        "dream",
        "sd-metadata",
        "generation time",
        "source"
    )

    private val XMP_TAG_PATTERNS = listOf(
        "DigitalSourceType" to Regex("""(?:iptcExt:)?DigitalSourceType["'=:\s>]+([^<"'\n]+)""", RegexOption.IGNORE_CASE),
        "CreatorTool" to Regex("""(?:xmp:)?CreatorTool[=>"\s]+([^<"\n]+)""", RegexOption.IGNORE_CASE),
        "SoftwareAgent" to Regex("""(?:stEvt:)?softwareAgent[=>"\s]+([^<"\n]+)""", RegexOption.IGNORE_CASE),
        "Credit" to Regex("""(?:photoshop:)?Credit[=>"\s]+([^<"\n]+)""", RegexOption.IGNORE_CASE),
        "DigitalImageGUID" to Regex("""DigitalImageGUID[=>"\s]+([^<"\n]+)""", RegexOption.IGNORE_CASE)
    )

    fun scan(
        exif: EditableMetadata,
        binary: BinaryMetadataParser.ParsedBinaryMetadata
    ): List<AiTagFinding> {
        val findings = mutableListOf<AiTagFinding>()

        // 1. C2PA / JUMBF Content Credentials boxes
        for (box in binary.c2paBoxes) {
            findings.add(
                AiTagFinding(
                    source = "C2PA JUMBF",
                    fieldName = box.boxType,
                    rawValue = "Offset ${box.offset}, ${box.length} bytes · ${box.preview}",
                    severity = AiFindingSeverity.PROVENANCE_C2PA
                )
            )
        }

        // 2. XMP XML inspection
        val xmp = binary.xmpXml
        if (!xmp.isNullOrBlank()) {
            for ((label, regex) in XMP_TAG_PATTERNS) {
                val match = regex.find(xmp)
                val valText = match?.groupValues?.getOrNull(1)?.trim()
                if (!valText.isNullOrBlank()) {
                    val isAi = AI_KEYWORDS.any { valText.contains(it, ignoreCase = true) } ||
                        label == "DigitalSourceType"
                    findings.add(
                        AiTagFinding(
                            source = "XMP",
                            fieldName = label,
                            rawValue = valText,
                            severity = if (isAi) AiFindingSeverity.AI_MARKER else AiFindingSeverity.SOFTWARE_EDIT
                        )
                    )
                }
            }
            for (kw in AI_KEYWORDS) {
                if (xmp.contains(kw, ignoreCase = true) &&
                    findings.none { it.rawValue.contains(kw, ignoreCase = true) }
                ) {
                    findings.add(
                        AiTagFinding(
                            source = "XMP",
                            fieldName = "AI Signature",
                            rawValue = "Matched '$kw' in XMP packet",
                            severity = AiFindingSeverity.AI_MARKER
                        )
                    )
                }
            }
        }

        // 3. PNG text chunks (parameters, prompt, workflow, etc.)
        for (chunk in binary.pngTextChunks) {
            val isPromptKey = chunk.keyword.lowercase() in PNG_PROMPT_KEYS
            val hasAiKw = AI_KEYWORDS.any { chunk.text.contains(it, ignoreCase = true) }
            if (isPromptKey || hasAiKw) {
                findings.add(
                    AiTagFinding(
                        source = "PNG ${chunk.chunkType}",
                        fieldName = chunk.keyword,
                        rawValue = chunk.text.take(400),
                        severity = if (isPromptKey || hasAiKw) AiFindingSeverity.AI_MARKER else AiFindingSeverity.SOFTWARE_EDIT
                    )
                )
            }
        }

        // 4. IPTC tags
        for ((k, v) in binary.iptcTags) {
            val hasAi = AI_KEYWORDS.any { v.contains(it, ignoreCase = true) }
            if (hasAi || k == "Credit" || k == "Source") {
                findings.add(
                    AiTagFinding(
                        source = "IPTC",
                        fieldName = k,
                        rawValue = v,
                        severity = if (hasAi) AiFindingSeverity.AI_MARKER else AiFindingSeverity.SOFTWARE_EDIT
                    )
                )
            }
        }

        // 5. EXIF Software / UserComment / ImageDescription
        listOf(
            "Software" to exif.software,
            "UserComment" to exif.userComment,
            "ImageDescription" to exif.imageDescription
        ).forEach { (field, value) ->
            if (value.isNotBlank()) {
                val hasAi = AI_KEYWORDS.any { value.contains(it, ignoreCase = true) }
                if (hasAi || field == "Software") {
                    findings.add(
                        AiTagFinding(
                            source = "EXIF",
                            fieldName = field,
                            rawValue = value,
                            severity = if (hasAi) AiFindingSeverity.AI_MARKER else AiFindingSeverity.SOFTWARE_EDIT
                        )
                    )
                }
            }
        }

        return findings.distinctBy { "${it.source}|${it.fieldName}|${it.rawValue}" }
    }
}
