package com.starboyzind.metaforgepro.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.starboyzind.metaforgepro.metadata.AiFindingSeverity
import com.starboyzind.metaforgepro.metadata.AiTagScanner
import com.starboyzind.metaforgepro.metadata.BinaryMetadataParser
import com.starboyzind.metaforgepro.metadata.EditProvenanceDetector
import com.starboyzind.metaforgepro.metadata.EditStatus
import com.starboyzind.metaforgepro.metadata.EditableMetadata
import com.starboyzind.metaforgepro.metadata.GalleryPhoto
import com.starboyzind.metaforgepro.metadata.MediaType
import com.starboyzind.metaforgepro.metadata.VideoMetadataParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

class MediaRepository(private val context: Context) {

    suspend fun loadGalleryPhotos(limit: Int = 500): List<GalleryPhoto> = withContext(Dispatchers.IO) {
        val photos = queryImages(limit / 2 + 100)
        val videos = queryVideos(limit / 2)
        (photos + videos)
            .sortedByDescending { if (it.dateTakenMs > 0) it.dateTakenMs else it.dateAddedSec * 1000L }
            .take(limit)
    }

    private fun queryImages(limit: Int): List<GalleryPhoto> {
        val result = mutableListOf<GalleryPhoto>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN
        )

        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)

                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val name = cursor.getString(nameCol) ?: "image_$id"
                    val folder = cursor.getString(bucketCol) ?: "Pictures"
                    val mime = cursor.getString(mimeCol) ?: "image/jpeg"
                    val size = cursor.getLong(sizeCol)
                    val w = cursor.getInt(wCol)
                    val h = cursor.getInt(hCol)
                    val added = cursor.getLong(addedCol)
                    val taken = cursor.getLong(takenCol)

                    val probe = quickProbeImage(uri, size, name)
                    result.add(
                        GalleryPhoto(
                            id = id,
                            uri = uri,
                            displayName = name,
                            folderName = folder,
                            mimeType = mime,
                            sizeBytes = size,
                            width = w,
                            height = h,
                            dateAddedSec = added,
                            dateTakenMs = taken,
                            mediaType = MediaType.PHOTO,
                            hasGps = probe.hasGps,
                            hasAiTags = probe.hasAiTags,
                            cameraModel = probe.cameraModel,
                            isHeavyMetadata = probe.isHeavy,
                            isEdited = probe.isEdited,
                            editToolSummary = probe.editTool
                        )
                    )
                    count++
                }
            }
        }
        return result
    }

    private fun queryVideos(limit: Int): List<GalleryPhoto> {
        val result = mutableListOf<GalleryPhoto>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_TAKEN
        )

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)

                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val name = cursor.getString(nameCol) ?: "video_$id"
                    val folder = cursor.getString(bucketCol) ?: "Movies"
                    val mime = cursor.getString(mimeCol) ?: "video/mp4"
                    val size = cursor.getLong(sizeCol)
                    val w = cursor.getInt(wCol)
                    val h = cursor.getInt(hCol)
                    val dur = cursor.getLong(durCol)
                    val added = cursor.getLong(addedCol)
                    val taken = cursor.getLong(takenCol)

                    val probe = quickProbeVideo(uri, size, name)
                    result.add(
                        GalleryPhoto(
                            id = -id - 1_000_000L, // Distinct negative key from image IDs
                            uri = uri,
                            displayName = name,
                            folderName = folder,
                            mimeType = mime,
                            sizeBytes = size,
                            width = w,
                            height = h,
                            dateAddedSec = added,
                            dateTakenMs = taken,
                            mediaType = MediaType.VIDEO,
                            durationMs = dur,
                            hasGps = probe.hasGps,
                            hasAiTags = probe.hasAiTags,
                            cameraModel = probe.cameraModel,
                            isHeavyMetadata = probe.isHeavy,
                            isEdited = probe.isEdited,
                            editToolSummary = probe.editTool
                        )
                    )
                    count++
                }
            }
        }
        return result
    }

    private data class QuickProbe(
        val hasGps: Boolean = false,
        val hasAiTags: Boolean = false,
        val cameraModel: String = "",
        val isHeavy: Boolean = false,
        val isEdited: Boolean = false,
        val editTool: String = ""
    )

    private fun quickProbeImage(uri: Uri, sizeBytes: Long, name: String): QuickProbe {
        return runCatching {
            val targetUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
            } else uri

            val header = context.contentResolver.openInputStream(targetUri)?.use { input ->
                val buf = ByteArray(96 * 1024)
                val read = input.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            } ?: return QuickProbe()

            val exif = runCatching { ExifInterface(ByteArrayInputStream(header)) }.getOrNull()
            val hasGps = exif?.latLong != null
            val make = exif?.getAttribute(ExifInterface.TAG_MAKE).orEmpty()
            val model = exif?.getAttribute(ExifInterface.TAG_MODEL).orEmpty()
            val software = exif?.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty()
            val binary = BinaryMetadataParser.parse(header)
            val editable = EditableMetadata(make = make, model = model, software = software)
            val findings = AiTagScanner.scan(editable, binary)
            val hasAi = findings.any { it.severity != AiFindingSeverity.SOFTWARE_EDIT }
            val isHeavy = (binary.xmpXml?.length ?: 0) > 1500 ||
                binary.pngTextChunks.isNotEmpty() ||
                binary.c2paBoxes.isNotEmpty() ||
                sizeBytes > 6_000_000L

            val prov = EditProvenanceDetector.analyze(
                exif = editable,
                xmpXml = binary.xmpXml,
                iptcTags = binary.iptcTags,
                pngChunks = binary.pngTextChunks,
                c2paBoxes = binary.c2paBoxes,
                aiFindings = findings,
                videoInfo = null,
                fileName = name
            )
            val edited = prov.status != EditStatus.ORIGINAL_CAPTURE

            QuickProbe(
                hasGps = hasGps,
                hasAiTags = hasAi,
                cameraModel = model,
                isHeavy = isHeavy,
                isEdited = edited,
                editTool = if (edited) prov.detectedTool else ""
            )
        }.getOrDefault(QuickProbe())
    }

    private fun quickProbeVideo(uri: Uri, sizeBytes: Long, name: String): QuickProbe {
        return runCatching {
            val header = context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(128 * 1024)
                val read = input.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            } ?: ByteArray(0)
            val atoms = VideoMetadataParser.parseMp4Atoms(header)
            val encoder = atoms.atoms["Encoder / Tool"] ?: atoms.atoms["Software"] ?: atoms.atoms["Handler"].orEmpty()
            val hasGps = atoms.atoms.containsKey("GPS Coordinates")
            val hasAi = atoms.c2paBoxes.isNotEmpty() || (atoms.xmpXml?.contains("algorithmic", true) == true)
            val isEdited = encoder.isNotBlank() || name.contains("capcut", true) || name.contains("vn", true) || name.contains("inshot", true)
            QuickProbe(
                hasGps = hasGps,
                hasAiTags = hasAi,
                cameraModel = atoms.atoms["Camera Model"].orEmpty(),
                isHeavy = sizeBytes > 25_000_000L || atoms.xmpXml != null,
                isEdited = isEdited,
                editTool = encoder
            )
        }.getOrDefault(QuickProbe())
    }

    suspend fun saveAsNewCopy(
        displayName: String,
        mimeType: String,
        bytes: ByteArray
    ): Uri? = withContext(Dispatchers.IO) {
        val cleanName = displayName.substringBeforeLast('.')
        val ext = when {
            mimeType.contains("png", true) -> "png"
            mimeType.contains("webp", true) -> "webp"
            else -> "jpg"
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${cleanName}_metaforge.$ext")
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/MetaForgePro"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val newUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null
        resolver.openOutputStream(newUri)?.use { out ->
            out.write(bytes)
            out.flush()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(newUri, values, null, null)
        }
        newUri
    }

    suspend fun overwriteUri(uri: Uri, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            }
            true
        }.getOrDefault(false)
    }
}
