package com.litapp.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest
import java.util.UUID

data class DecodedThumbnail(val bytes: ByteArray, val width: Int, val height: Int)

fun interface AttachmentDecoder {
    /** Returns a raster bounded to the requested pixel limit, or null on malformed input. */
    fun decodeThumbnail(encoded: ByteArray, maxDecodedPixels: Long): DecodedThumbnail?
}

/** Uses bounds-only inspection before allocation, then samples large sources down. */
object AndroidAttachmentDecoder : AttachmentDecoder {
    override fun decodeThumbnail(encoded: ByteArray, maxDecodedPixels: Long): DecodedThumbnail? {
        if (encoded.isEmpty() || maxDecodedPixels <= 0) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(encoded, 0, encoded.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null

        var sample = 1
        while (width.toLong() / sample * (height.toLong() / sample) > maxDecodedPixels) {
            if (sample > (1 shl 29)) return null
            sample *= 2
        }
        val bitmap = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }) ?: return null
        return try {
            val pixels = bitmap.width.toLong() * bitmap.height
            if (pixels > maxDecodedPixels) return null
            val output = ByteArrayOutputStream()
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) return null
            DecodedThumbnail(output.toByteArray(), bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }
}

/**
 * Bounded, atomic disk cache. Population is explicit, offline reads never fetch,
 * and the full-size payload is only exposed through the separate explicit method.
 */
class AttachmentMediaCache(
    private val directory: File,
    private val decoder: AttachmentDecoder = AndroidAttachmentDecoder,
    private val maxEncodedBytes: Int = 8 * 1024 * 1024,
    private val maxDecodedPixels: Long = 1_500_000,
) {
    fun cacheThumbnail(attachment: EligibleAttachment, sourceBytes: ByteArray): Boolean {
        if (sourceBytes.isEmpty() || sourceBytes.size > maxEncodedBytes) return false
        val thumbnail = runCatching { decoder.decodeThumbnail(sourceBytes, maxDecodedPixels) }.getOrNull() ?: return false
        if (thumbnail.bytes.isEmpty() || thumbnail.bytes.size > maxEncodedBytes) return false
        if (thumbnail.width <= 0 || thumbnail.height <= 0 || thumbnail.width.toLong() * thumbnail.height > maxDecodedPixels) return false
        return runCatching {
            if (!directory.exists() && !directory.mkdirs()) return false
            atomicWrite(thumbnailFile(attachment), thumbnail.bytes)
            true
        }.getOrDefault(false)
    }

    /** Cache only after the user explicitly requests the full-size illustration. */
    fun cacheFullSize(attachment: EligibleAttachment, fullSizeBytes: ByteArray): Boolean {
        if (fullSizeBytes.isEmpty() || fullSizeBytes.size > maxEncodedBytes) return false
        return runCatching {
            if (!directory.exists() && !directory.mkdirs()) return false
            atomicWrite(fullSizeFile(attachment), fullSizeBytes)
            true
        }.getOrDefault(false)
    }

    /** Reads only a previously cached thumbnail. A miss or decode error returns null. */
    fun openThumbnail(attachment: EligibleAttachment): DecodedThumbnail? {
        val file = thumbnailFile(attachment)
        if (!file.isFile || file.length() <= 0 || file.length() > maxEncodedBytes) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        return runCatching { decoder.decodeThumbnail(bytes, maxDecodedPixels) }.getOrNull()?.takeIf {
            it.bytes.isNotEmpty() && it.bytes.size <= maxEncodedBytes && it.width > 0 && it.height > 0 &&
                it.width.toLong() * it.height <= maxDecodedPixels
        }
    }

    /** Explicit full-size action only. Returns encoded bytes; callers decide when to decode/display. */
    fun openFullSize(attachment: EligibleAttachment): ByteArray? {
        val file = fullSizeFile(attachment)
        if (!file.isFile || file.length() <= 0 || file.length() > maxEncodedBytes) return null
        return runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() && it.size <= maxEncodedBytes }
    }

    private fun thumbnailFile(attachment: EligibleAttachment) = File(directory, "${cacheKey(attachment)}.thumb")
    private fun fullSizeFile(attachment: EligibleAttachment) = File(directory, "${cacheKey(attachment)}.full")

    private fun cacheKey(attachment: EligibleAttachment): String = MessageDigest.getInstance("SHA-256")
        .digest("${attachment.workId}\n${attachment.mediaId}".toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun atomicWrite(target: File, bytes: ByteArray) {
        val temp = File(directory, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            temp.outputStream().use { it.write(bytes); it.fd.sync() }
            try {
                Files.move(temp.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.move(temp.toPath(), target.toPath(), REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }
}
