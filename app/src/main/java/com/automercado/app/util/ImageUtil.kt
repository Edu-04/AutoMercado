package com.automercado.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Fotos de los productos. Firebase Storage ya exige plan de pago, así que cada foto se reduce
 * y comprime en el teléfono (JPEG ~600px, máx. ~60 KB) y se guarda como texto Base64 junto al producto
 * (Room local + Firestore). Con hasta 8 fotos el documento queda por debajo del límite de 1 MB de Firestore.
 */
object ImageUtil {

    const val MAX_FOTOS = 8
    private const val SEP = "|"   // Base64 no contiene este carácter

    fun split(fotos: String): List<String> = if (fotos.isBlank()) emptyList() else fotos.split(SEP)
    fun join(fotos: List<String>): String = fotos.joinToString(SEP)

    /** Lee una imagen de la galería, corrige la rotación, la reduce y la devuelve en Base64. */
    fun uriToBase64(context: Context, uri: Uri, maxSide: Int = 600): String? {
        return try {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null

            val orientation = resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            }
            val scale = min(1f, maxSide.toFloat() / max(bmp.width, bmp.height))
            matrix.postScale(scale, scale)
            val result = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)

            var quality = 70
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                result.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 10
            } while (bytes.size > 60_000 && quality >= 25)

            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Convierte el Base64 en imagen (con caché) del ancho aproximado pedido. */
    fun bitmapFrom(base64: String, targetWidth: Int): Bitmap? {
        val key = "${base64.hashCode()}_$targetWidth"
        cache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.also { cache.put(key, it) }
        } catch (e: Exception) {
            null
        }
    }
}
