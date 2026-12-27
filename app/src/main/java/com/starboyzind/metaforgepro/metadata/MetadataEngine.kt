package com.starboyzind.metaforgepro.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.starboyzind.metaforgepro.security.KeystoreCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

object MetadataEngine {

    fun readOriginalBytes(context: Context, uri: Uri): ByteArray? {
        return runCatching {
            val targetUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
            } else {
                uri
            }
            context.contentResolver.openInputStream(targetUri)?.use { it.readBytes() }
        }.getOrElse {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
        }
    }

    suspend fun inspectPhoto(context: Context, photo: GalleryPhoto): FullPhotoInspection? =
        withContext(Dispatchers.IO) {
            if (photo.mediaType == MediaType.VIDEO) {
                return@withContext inspectVideo(context, photo)
            }
            val bytes = readOriginalBytes(context, photo.uri) ?: return@withContext null
            inspectBytes(photo, bytes)
        }

    private fun inspectVideo(context: Context, photo: GalleryPhoto): FullPhotoInspection {
        val headerBytes = runCatching {
            context.contentResolver.openInputStream(photo.uri)?.use { input ->
                val buf = ByteArray(512 * 1024)
                val read = input.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            }
        }.getOrNull() ?: ByteArray(0)

        val (videoInfo, atoms) = VideoMetadataParser.extractVideoInfo(context, photo.uri, headerBytes)
        val editable = EditableMetadata(
            make = atoms.atoms["Camera Make"].orEmpty(),
            model = atoms.atoms["Camera Model"].orEmpty(),
            dateTimeOriginal = videoInfo.captureDate,
            latitude = parseIso6709Lat(videoInfo.locationRaw),
            longitude = parseIso6709Lon(videoInfo.locationRaw),
            artist = atoms.atoms["Artist"].orEmpty(),
            copyright = atoms.atoms["Copyright"].orEmpty(),
            software = videoInfo.encoderTool,
            imageDescription = atoms.atoms["Comment"].orEmpty()
        )
        val binary = BinaryMetadataParser.ParsedBinaryMetadata(
            xmpXml = atoms.xmpXml,
            c2paBoxes = atoms.c2paBoxes
        )
        val aiFindings = AiTagScanner.scan(editable, binary)
        val frameBmp = VideoMetadataParser.extractVideoFrame(context, photo.uri)
        val forensics = buildVideoForensicsReport(photo, headerBytes, frameBmp)
        val provenance = EditProvenanceDetector.analyze(
            exif = editable,
            xmpXml = atoms.xmpXml,
            iptcTags = emptyMap(),
            pngChunks = emptyList(),
            c2paBoxes = atoms.c2paBoxes,
            aiFindings = aiFindings,
            videoInfo = videoInfo,
            fileName = photo.displayName
        )

        return FullPhotoInspection(
            photo = photo,
            original = editable,
            forensics = forensics,
            xmpRawXml = atoms.xmpXml,
            iptcTags = emptyMap(),
            pngTextChunks = emptyList(),
            c2paBoxes = atoms.c2paBoxes,
            aiFindings = aiFindings,
            videoInfo = videoInfo,
            editProvenance = provenance
        )
    }

    fun inspectBytes(photo: GalleryPhoto, bytes: ByteArray): FullPhotoInspection {
        val exif = runCatching { ExifInterface(ByteArrayInputStream(bytes)) }.getOrNull()
        val editable = exif?.let { extractEditableMetadata(it) } ?: EditableMetadata()
        val binary = BinaryMetadataParser.parse(bytes)
        val aiFindings = AiTagScanner.scan(editable, binary)
        val forensics = buildForensicsReport(photo, bytes, exif)
        val provenance = EditProvenanceDetector.analyze(
            exif = editable,
            xmpXml = binary.xmpXml,
            iptcTags = binary.iptcTags,
            pngChunks = binary.pngTextChunks,
            c2paBoxes = binary.c2paBoxes,
            aiFindings = aiFindings,
            videoInfo = null,
            fileName = photo.displayName
        )

        return FullPhotoInspection(
            photo = photo,
            original = editable,
            forensics = forensics,
            xmpRawXml = binary.xmpXml,
            iptcTags = binary.iptcTags,
            pngTextChunks = binary.pngTextChunks,
            c2paBoxes = binary.c2paBoxes,
            aiFindings = aiFindings,
            videoInfo = null,
            editProvenance = provenance
        )
    }

    private fun extractEditableMetadata(exif: ExifInterface): EditableMetadata {
        val latLong = exif.latLong
        val alt = exif.getAltitude(Double.NaN)
        return EditableMetadata(
            make = exif.getAttribute(ExifInterface.TAG_MAKE).orEmpty(),
            model = exif.getAttribute(ExifInterface.TAG_MODEL).orEmpty(),
            lensModel = exif.getAttribute(ExifInterface.TAG_LENS_MODEL).orEmpty(),
            focalLength = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH).orEmpty(),
            fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER).orEmpty(),
            exposureTime = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME).orEmpty(),
            iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY).orEmpty(),
            flash = exif.getAttribute(ExifInterface.TAG_FLASH).orEmpty(),
            whiteBalance = exif.getAttribute(ExifInterface.TAG_WHITE_BALANCE).orEmpty(),
            meteringMode = exif.getAttribute(ExifInterface.TAG_METERING_MODE).orEmpty(),
            dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL).orEmpty(),
            dateTimeDigitized = exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED).orEmpty(),
            subSecTime = exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL).orEmpty(),
            offsetTimeOriginal = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL).orEmpty(),
            latitude = latLong?.getOrNull(0)?.let { "%.6f".format(Locale.US, it) }.orEmpty(),
            longitude = latLong?.getOrNull(1)?.let { "%.6f".format(Locale.US, it) }.orEmpty(),
            altitude = if (!alt.isNaN()) "%.1f".format(Locale.US, alt) else "",
            gpsTimestamp = exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP).orEmpty() +
                " " + exif.getAttribute(ExifInterface.TAG_GPS_TIMESTAMP).orEmpty(),
            artist = exif.getAttribute(ExifInterface.TAG_ARTIST).orEmpty(),
            copyright = exif.getAttribute(ExifInterface.TAG_COPYRIGHT).orEmpty(),
            software = exif.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty(),
            userComment = exif.getAttribute(ExifInterface.TAG_USER_COMMENT).orEmpty(),
            imageDescription = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION).orEmpty(),
            orientation = exif.getAttribute(ExifInterface.TAG_ORIENTATION) ?: "1"
        ).let { it.copy(gpsTimestamp = it.gpsTimestamp.trim()) }
    }

    private fun buildForensicsReport(
        photo: GalleryPhoto,
        bytes: ByteArray,
        exif: ExifInterface?
    ): ForensicsReport {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val w = bounds.outWidth.takeIf { it > 0 } ?: photo.width
        val h = bounds.outHeight.takeIf { it > 0 } ?: photo.height
        val mp = if (w > 0 && h > 0) DecimalFormat("0.00").format((w.toLong() * h) / 1_000_000.0) + " MP" else "—"
        val ratio = if (w > 0 && h > 0) {
            val g = gcd(w, h)
            "${w / g}:${h / g}"
        } else "—"

        val colorSpace = when (exif?.getAttributeInt(ExifInterface.TAG_COLOR_SPACE, -1)) {
            1 -> "sRGB"
            65535 -> "Uncalibrated / AdobeRGB"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                bounds.outColorSpace?.name ?: "sRGB"
            } else "sRGB"
        }

        val sha256 = KeystoreCryptoManager.sha256Hex(bytes)

        val redBins = IntArray(64)
        val greenBins = IntArray(64)
        val blueBins = IntArray(64)
        val colorBuckets = HashMap<Int, Int>()

        // Decode downsampled bitmap for fast, accurate histogram & palette extraction
        val sample = maxOf(1, maxOf(w, h) / 256)
        val bmpOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bmpOpts)
        if (bmp != null) {
            val pixels = IntArray(bmp.width * bmp.height)
            bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            for (p in pixels) {
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                redBins[r shr 2]++
                greenBins[g shr 2]++
                blueBins[b shr 2]++
                val bucket = ((r and 0xF0) shl 16) or ((g and 0xF0) shl 8) or (b and 0xF0)
                colorBuckets[bucket] = (colorBuckets[bucket] ?: 0) + 1
            }
            bmp.recycle()
        }

        val dominantHex = colorBuckets.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { "#%06X".format(it.key) }

        return ForensicsReport(
            width = w,
            height = h,
            megapixels = mp,
            aspectRatio = ratio,
            colorSpace = colorSpace,
            fileSizeFormatted = formatBytes(bytes.size.toLong()),
            mimeType = photo.mimeType,
            sha256 = sha256,
            redHistogram = redBins,
            greenHistogram = greenBins,
            blueHistogram = blueBins,
            dominantHexColors = dominantHex
        )
    }

    private fun buildVideoForensicsReport(
        photo: GalleryPhoto,
        headerBytes: ByteArray,
        frameBmp: Bitmap?
    ): ForensicsReport {
        val w = frameBmp?.width?.takeIf { it > 0 } ?: photo.width
        val h = frameBmp?.height?.takeIf { it > 0 } ?: photo.height
        val mp = if (w > 0 && h > 0) DecimalFormat("0.00").format((w.toLong() * h) / 1_000_000.0) + " MP" else "—"
        val ratio = if (w > 0 && h > 0) {
            val g = gcd(w, h)
            "${w / g}:${h / g}"
        } else "—"

        val redBins = IntArray(64)
        val greenBins = IntArray(64)
        val blueBins = IntArray(64)
        val colorBuckets = HashMap<Int, Int>()

        if (frameBmp != null) {
            val scaled = Bitmap.createScaledBitmap(frameBmp, minOf(frameBmp.width, 192), minOf(frameBmp.height, 192), true)
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            for (p in pixels) {
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                redBins[r shr 2]++
                greenBins[g shr 2]++
                blueBins[b shr 2]++
                val bucket = ((r and 0xF0) shl 16) or ((g and 0xF0) shl 8) or (b and 0xF0)
                colorBuckets[bucket] = (colorBuckets[bucket] ?: 0) + 1
            }
            if (scaled !== frameBmp) scaled.recycle()
            frameBmp.recycle()
        }

        val dominantHex = colorBuckets.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { "#%06X".format(it.key) }

        return ForensicsReport(
            width = w,
            height = h,
            megapixels = mp,
            aspectRatio = ratio,
            colorSpace = "YUV / Rec.709",
            fileSizeFormatted = formatBytes(photo.sizeBytes),
            mimeType = photo.mimeType,
            sha256 = KeystoreCryptoManager.sha256Hex(headerBytes) + " (header)",
            redHistogram = redBins,
            greenHistogram = greenBins,
            blueHistogram = blueBins,
            dominantHexColors = dominantHex
        )
    }

    private fun parseIso6709Lat(raw: String): String {
        val m = Regex("""([+-]\d+\.\d+)([+-]\d+\.\d+)""").find(raw)
        return m?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun parseIso6709Lon(raw: String): String {
        val m = Regex("""([+-]\d+\.\d+)([+-]\d+\.\d+)""").find(raw)
        return m?.groupValues?.getOrNull(2).orEmpty()
    }

    suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext "Geocoder unavailable"
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        val addr = addresses.firstOrNull()
                        val text = listOfNotNull(
                            addr?.locality ?: addr?.subAdminArea,
                            addr?.adminArea,
                            addr?.countryName
                        ).joinToString(", ").ifBlank { addr?.getAddressLine(0) ?: "Unknown location" }
                        cont.resume(text)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val list = runCatching { geocoder.getFromLocation(lat, lon, 1) }.getOrNull()
                val addr = list?.firstOrNull()
                listOfNotNull(
                    addr?.locality ?: addr?.subAdminArea,
                    addr?.adminArea,
                    addr?.countryName
                ).joinToString(", ").ifBlank { "Unknown location" }
            }
        }

    fun computeDiff(before: EditableMetadata, after: EditableMetadata): List<MetadataDiffItem> {
        val pairs = listOf(
            Triple("Make", before.make, after.make),
            Triple("Model", before.model, after.model),
            Triple("Lens Model", before.lensModel, after.lensModel),
            Triple("Focal Length", before.focalLength, after.focalLength),
            Triple("Aperture (f/)", before.fNumber, after.fNumber),
            Triple("Shutter Speed", before.exposureTime, after.exposureTime),
            Triple("ISO", before.iso, after.iso),
            Triple("Flash", before.flash, after.flash),
            Triple("White Balance", before.whiteBalance, after.whiteBalance),
            Triple("Metering Mode", before.meteringMode, after.meteringMode),
            Triple("DateTimeOriginal", before.dateTimeOriginal, after.dateTimeOriginal),
            Triple("DateTimeDigitized", before.dateTimeDigitized, after.dateTimeDigitized),
            Triple("SubSecTime", before.subSecTime, after.subSecTime),
            Triple("Timezone Offset", before.offsetTimeOriginal, after.offsetTimeOriginal),
            Triple("Latitude", before.latitude, after.latitude),
            Triple("Longitude", before.longitude, after.longitude),
            Triple("Altitude (m)", before.altitude, after.altitude),
            Triple("Artist", before.artist, after.artist),
            Triple("Copyright", before.copyright, after.copyright),
            Triple("Software", before.software, after.software),
            Triple("UserComment", before.userComment, after.userComment),
            Triple("ImageDescription", before.imageDescription, after.imageDescription),
            Triple("Orientation", before.orientation, after.orientation)
        )
        return pairs.filter { it.second != it.third }
            .map { MetadataDiffItem(it.first, it.second.ifBlank { "—" }, it.third.ifBlank { "—" }) }
    }

    fun applyMetadataToBytes(
        context: Context,
        srcBytes: ByteArray,
        edited: EditableMetadata,
        ext: String = "jpg"
    ): ByteArray {
        val tmp = File.createTempFile("mf_edit_", ".$ext", context.cacheDir)
        return try {
            tmp.writeBytes(srcBytes)
            val exif = ExifInterface(tmp.absolutePath)
            setOrClear(exif, ExifInterface.TAG_MAKE, edited.make)
            setOrClear(exif, ExifInterface.TAG_MODEL, edited.model)
            setOrClear(exif, ExifInterface.TAG_LENS_MODEL, edited.lensModel)
            setOrClear(exif, ExifInterface.TAG_FOCAL_LENGTH, edited.focalLength)
            setOrClear(exif, ExifInterface.TAG_F_NUMBER, edited.fNumber)
            setOrClear(exif, ExifInterface.TAG_EXPOSURE_TIME, edited.exposureTime)
            setOrClear(exif, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, edited.iso)
            setOrClear(exif, ExifInterface.TAG_FLASH, edited.flash)
            setOrClear(exif, ExifInterface.TAG_WHITE_BALANCE, edited.whiteBalance)
            setOrClear(exif, ExifInterface.TAG_METERING_MODE, edited.meteringMode)
            setOrClear(exif, ExifInterface.TAG_DATETIME_ORIGINAL, edited.dateTimeOriginal)
            setOrClear(exif, ExifInterface.TAG_DATETIME_DIGITIZED, edited.dateTimeDigitized)
            setOrClear(exif, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, edited.subSecTime)
            setOrClear(exif, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, edited.offsetTimeOriginal)
            setOrClear(exif, ExifInterface.TAG_ARTIST, edited.artist)
            setOrClear(exif, ExifInterface.TAG_COPYRIGHT, edited.copyright)
            setOrClear(exif, ExifInterface.TAG_SOFTWARE, edited.software)
            setOrClear(exif, ExifInterface.TAG_USER_COMMENT, edited.userComment)
            setOrClear(exif, ExifInterface.TAG_IMAGE_DESCRIPTION, edited.imageDescription)
            setOrClear(exif, ExifInterface.TAG_ORIENTATION, edited.orientation)

            val lat = edited.latitude.toDoubleOrNull()
            val lon = edited.longitude.toDoubleOrNull()
            if (lat != null && lon != null) {
                exif.setLatLong(lat, lon)
                val alt = edited.altitude.toDoubleOrNull()
                if (alt != null) {
                    exif.setAltitude(alt)
                }
            } else if (edited.latitude.isBlank() && edited.longitude.isBlank()) {
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, null)
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, null)
                exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
                exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, null)
            }
            exif.saveAttributes()
            tmp.readBytes()
        } finally {
            tmp.delete()
        }
    }

    /**
     * Nuclear Privacy Scrub: Re-encodes pixels to completely remove EXIF, XMP, IPTC, C2PA, GPS, and embedded thumbnails.
     */
    fun nuclearPrivacyScrub(
        srcBytes: ByteArray,
        mimeType: String,
        quality: Int = 96
    ): ByteArray {
        val exif = runCatching { ExifInterface(ByteArrayInputStream(srcBytes)) }.getOrNull()
        val orientation = exif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val rawBmp = BitmapFactory.decodeByteArray(srcBytes, 0, srcBytes.size)
            ?: return srcBytes
        val orientedBmp = applyOrientation(rawBmp, orientation)

        val out = ByteArrayOutputStream()
        val format = when {
            mimeType.contains("png", ignoreCase = true) -> Bitmap.CompressFormat.PNG
            mimeType.contains("webp", ignoreCase = true) -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            else -> Bitmap.CompressFormat.JPEG
        }
        orientedBmp.compress(format, quality.coerceIn(90, 100), out)
        if (orientedBmp !== rawBmp) orientedBmp.recycle()
        rawBmp.recycle()
        return out.toByteArray()
    }

    fun shiftExifDateTime(dateTimeStr: String, deltaHours: Int): String {
        val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
        val parsed = runCatching { fmt.parse(dateTimeStr) }.getOrNull()
        val baseTime = parsed?.time ?: System.currentTimeMillis()
        val shifted = Date(baseTime + deltaHours * 3600_000L)
        return fmt.format(shifted)
    }

    fun randomGpsPair(): Pair<String, String> {
        val lat = Random.nextDouble(-60.0, 65.0)
        val lon = Random.nextDouble(-140.0, 150.0)
        return "%.6f".format(Locale.US, lat) to "%.6f".format(Locale.US, lon)
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun setOrClear(exif: ExifInterface, tag: String, value: String) {
        if (value.isBlank()) {
            exif.setAttribute(tag, null)
        } else {
            exif.setAttribute(tag, value.trim())
        }
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) abs(a) else gcd(b, a % b)

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return DecimalFormat("0.0").format(kb) + " KB"
        val mb = kb / 1024.0
        return DecimalFormat("0.00").format(mb) + " MB"
    }
}
