package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.net.Uri
import android.util.LruCache
import com.example.R
import java.io.File
import java.io.FileOutputStream

/**
 * Thread-safe brand and custom event logo asset helper.
 * GatherDesk logo is strictly used for the app's own branding (top bar / about / optional watermark).
 * User event logos are stored in app-private storage (`filesDir/event_logos/`) preserving aspect
 * ratio and PNG alpha transparency.
 */
object GatherDeskBrandAssets {
    @Volatile
    private var logoCache: Bitmap? = null

    private val customLogoCache = object : LruCache<String, Bitmap>(12) {}
    private val lock = Any()

    fun getLogoBitmap(context: Context): Bitmap? {
        val existing = logoCache
        if (existing != null && !existing.isRecycled) return existing
        synchronized(lock) {
            val recheck = logoCache
            if (recheck != null && !recheck.isRecycled) return recheck
            val decoded = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.gatherdesk_logo)
            }.getOrNull()
            logoCache = decoded
            return decoded
        }
    }

    fun getFullLogoBitmap(context: Context): Bitmap? = getLogoBitmap(context)

    fun getEmblemBitmap(context: Context): Bitmap? = getLogoBitmap(context)

    fun saveCustomLogoFromUri(context: Context, uri: Uri, eventId: String): Result<String> = runCatching {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            else -> "png"
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Could not open selected logo image.")
        saveCustomLogoBytes(context, bytes, ext, eventId).getOrThrow()
    }

    fun saveCustomLogoBytes(
        context: Context,
        bytes: ByteArray,
        extension: String = "png",
        eventId: String
    ): Result<String> = runCatching {
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalArgumentException("Selected file is not a valid image (PNG, JPG, or WebP).")
        decoded.recycle()

        val safeExt = when (extension.lowercase()) {
            "jpg", "jpeg" -> "jpg"
            "webp" -> "webp"
            else -> "png"
        }
        val dir = File(context.filesDir, "event_logos").apply { mkdirs() }
        val safeEvent = eventId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "event" }
        val file = File(dir, "logo_${safeEvent}_${System.currentTimeMillis()}.$safeExt")
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.flush()
        }
        file.absolutePath
    }

    fun loadCustomLogoBitmap(path: String?): Bitmap? {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val file = File(clean)
        if (!file.exists() || !file.isFile) return null
        val key = "${file.absolutePath}:${file.lastModified()}"
        customLogoCache.get(key)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        synchronized(lock) {
            customLogoCache.get(key)?.let { cached ->
                if (!cached.isRecycled) return cached
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > 1600) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
            if (decoded != null) {
                customLogoCache.put(key, decoded)
            }
            return decoded
        }
    }

    fun deleteCustomLogo(path: String?) {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            val file = File(clean)
            if (file.exists()) {
                customLogoCache.remove("${file.absolutePath}:${file.lastModified()}")
                file.delete()
            }
        }
    }

    /**
     * Optional subtle GatherDesk watermark drawn only when explicitly enabled in pass design settings.
     */
    fun drawPassWatermark(
        canvas: Canvas,
        cardWidth: Float,
        cardHeight: Float,
        emblem: Bitmap,
        tintHex: String = "#C5A059",
        alphaInt: Int = 20
    ) {
        val aspect = emblem.height.toFloat() / emblem.width.toFloat().coerceAtLeast(1f)
        val centerW = cardWidth * 0.56f
        val centerH = centerW * aspect
        val centerLeft = (cardWidth - centerW) / 2f
        val centerTop = (cardHeight - centerH) * 0.48f
        val centerDest = RectF(centerLeft, centerTop, centerLeft + centerW, centerTop + centerH)

        val tintColor = runCatching { Color.parseColor(tintHex) }.getOrDefault(Color.parseColor("#C5A059"))
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt.coerceIn(6, 48)
            colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(emblem, null, centerDest, centerPaint)
    }
}

