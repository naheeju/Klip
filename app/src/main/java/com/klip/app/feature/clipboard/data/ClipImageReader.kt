package com.klip.app.feature.clipboard.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt

/**
 * Reads a copied image in a form the laptop can paste. Upright PNG and JPEG
 * files that fit are passed through untouched; everything else is re-encoded.
 */
internal class ClipImageReader(private val resolver: ContentResolver) {

    fun isImage(uri: Uri): Boolean = uri.scheme == ContentResolver.SCHEME_CONTENT &&
        runCatching { resolver.getType(uri) }.getOrNull()?.startsWith("image/") == true

    /** Null if the image cannot be read or decoded. */
    suspend fun read(uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openInputStream(uri)?.use { it.readCapped() }?.let { prepare(it) }
        }.onFailure {
            // Only the error type, never the URI or the content.
            Log.w("klip", "could not read the copied image: ${it.javaClass.simpleName}")
        }.getOrNull()
    }

    private fun InputStream.readCapped(): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) return out.toByteArray()
            if (out.size() + count > MAX_SOURCE_BYTES) return null
            out.write(buffer, 0, count)
        }
    }

    private fun prepare(source: ByteArray): ByteArray? {
        if (source.size <= MAX_SEND_BYTES && isPasteable(source)) return source

        // ImageDecoder applies the EXIF orientation while decoding.
        var bitmap = ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(ByteBuffer.wrap(source)),
        ) { decoder, info, _ ->
            // A software bitmap is needed to compress it afterwards.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val pixels = info.size.width.toLong() * info.size.height
            if (pixels > MAX_PIXELS) {
                val factor = sqrt(MAX_PIXELS.toDouble() / pixels)
                decoder.setTargetSize(
                    (info.size.width * factor).toInt().coerceAtLeast(1),
                    (info.size.height * factor).toInt().coerceAtLeast(1),
                )
            }
        }

        // Transparency needs PNG; everything else is much smaller as JPEG.
        val format =
            if (bitmap.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        repeat(MAX_ATTEMPTS) {
            val out = ByteArrayOutputStream()
            if (!bitmap.compress(format, JPEG_QUALITY, out)) return null
            if (out.size() <= MAX_SEND_BYTES) return out.toByteArray()
            bitmap = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * SHRINK).toInt().coerceAtLeast(1),
                (bitmap.height * SHRINK).toInt().coerceAtLeast(1),
                true,
            )
        }
        return null
    }

    private fun isPasteable(source: ByteArray): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)
        return when (bounds.outMimeType) {
            "image/png" -> true
            // The daemon's PNG copy ignores EXIF, so a rotated JPEG must be redrawn.
            "image/jpeg" -> ExifInterface(source.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            ) in listOf(ExifInterface.ORIENTATION_UNDEFINED, ExifInterface.ORIENTATION_NORMAL)

            else -> false
        }
    }

    private companion object {
        const val MAX_SOURCE_BYTES = 64 * 1024 * 1024

        /** Stays below the 16 MiB send queue of the transport. */
        const val MAX_SEND_BYTES = 15 * 1024 * 1024
        const val MAX_PIXELS = 16_000_000L
        const val JPEG_QUALITY = 95
        const val MAX_ATTEMPTS = 4
        const val SHRINK = 0.75
    }
}
