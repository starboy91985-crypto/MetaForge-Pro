package com.starboyzind.metaforgepro.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.starboyzind.metaforgepro.config.AppConfig
import com.starboyzind.metaforgepro.data.db.VaultDao
import com.starboyzind.metaforgepro.data.db.VaultItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

class VaultStorageManager(
    private val context: Context,
    private val vaultDao: VaultDao
) {
    private val vaultDir: File
        get() = File(context.filesDir, AppConfig.VAULT_DIR_NAME).apply { mkdirs() }

    private val thumbsDir: File
        get() = File(context.filesDir, AppConfig.VAULT_THUMBS_DIR).apply { mkdirs() }

    suspend fun importBytesToVault(
        plainBytes: ByteArray,
        originalName: String,
        mimeType: String
    ): VaultItemEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val vaultFile = File(vaultDir, "$id.mfpv")
        val thumbFile = File(thumbsDir, "$id.mfpt")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size, bounds)
        val width = bounds.outWidth.coerceAtLeast(0)
        val height = bounds.outHeight.coerceAtLeast(0)

        // Generate encrypted thumbnail (max 360px)
        val thumbBytes = createThumbnailBytes(plainBytes, 360)
        KeystoreCryptoManager.encryptToFile(plainBytes, vaultFile)
        KeystoreCryptoManager.encryptToFile(thumbBytes, thumbFile)

        val entity = VaultItemEntity(
            encryptedOriginalName = KeystoreCryptoManager.encryptString(originalName),
            vaultFilePath = vaultFile.absolutePath,
            thumbFilePath = thumbFile.absolutePath,
            mimeType = mimeType,
            sizeBytes = plainBytes.size.toLong(),
            width = width,
            height = height
        )
        val insertedId = vaultDao.insert(entity)
        entity.copy(id = insertedId)
    }

    suspend fun decryptThumbnail(item: VaultItemEntity): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            KeystoreCryptoManager.decryptFromFile(File(item.thumbFilePath))
        }.getOrNull()
    }

    suspend fun decryptFullImage(item: VaultItemEntity): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            KeystoreCryptoManager.decryptFromFile(File(item.vaultFilePath))
        }.getOrNull()
    }

    fun decryptName(item: VaultItemEntity): String {
        return runCatching {
            KeystoreCryptoManager.decryptString(item.encryptedOriginalName)
        }.getOrDefault("vault_item_${item.id}")
    }

    suspend fun deleteVaultItem(item: VaultItemEntity) = withContext(Dispatchers.IO) {
        runCatching { File(item.vaultFilePath).delete() }
        runCatching { File(item.thumbFilePath).delete() }
        vaultDao.delete(item)
    }

    private fun createThumbnailBytes(plainBytes: ByteArray, maxDim: Int): ByteArray {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size, opts)
        var sample = 1
        while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size, decodeOpts)
            ?: return plainBytes
        val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height, 1f)
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        val scaled = if (w != bmp.width || h != bmp.height) {
            Bitmap.createScaledBitmap(bmp, w, h, true).also { bmp.recycle() }
        } else {
            bmp
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        scaled.recycle()
        return out.toByteArray()
    }
}
