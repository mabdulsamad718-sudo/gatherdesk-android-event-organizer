package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeGenerator {
    private val bitmapCache = object : LruCache<String, Bitmap>(32) {}

    /**
     * Generates a high-error-correction (Level H) QR bitmap with an optional centered
     * official GatherDesk emblem sized strictly within ~14.5% of the QR width so
     * finder/alignment modules remain intact and scanning stays fast & reliable.
     */
    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        foregroundColor: Int = Color.parseColor("#0A122A"),
        backgroundColor: Int = Color.WHITE,
        centerEmblem: Bitmap? = null
    ): Bitmap {
        val hasLogo = centerEmblem != null && !centerEmblem.isRecycled
        val cacheKey = "$content|$sizePx|$foregroundColor|$backgroundColor|$hasLogo"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix[x, y]) foregroundColor else backgroundColor
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }

        if (hasLogo && centerEmblem != null) {
            drawCenterEmblemPlate(bitmap, centerEmblem, backgroundColor)
        }

        bitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun generateBrandedQrBitmap(
        context: Context,
        content: String,
        sizePx: Int = 540,
        foregroundColor: Int = Color.parseColor("#0A122A"),
        backgroundColor: Int = Color.WHITE
    ): Bitmap {
        val emblem = GatherDeskBrandAssets.getEmblemBitmap(context)
        return generateQrBitmap(
            content = content,
            sizePx = sizePx,
            foregroundColor = foregroundColor,
            backgroundColor = backgroundColor,
            centerEmblem = emblem
        )
    }

    private fun drawCenterEmblemPlate(qrBitmap: Bitmap, emblem: Bitmap, qrBgColor: Int) {
        val canvas = Canvas(qrBitmap)
        val w = qrBitmap.width.toFloat()
        val h = qrBitmap.height.toFloat()

        // Keep total center badge strictly <= 15% of QR width (~2.1% area vs 30% Level H budget)
        val emblemAspect = emblem.height.toFloat() / emblem.width.toFloat().coerceAtLeast(1f)
        val plateWidth = w * 0.15f
        val plateHeight = (plateWidth * emblemAspect * 1.16f).coerceAtMost(h * 0.13f)
        val haloPad = (w * 0.012f).coerceAtLeast(3f)

        val cx = w / 2f
        val cy = h / 2f

        val outerHalo = RectF(
            cx - plateWidth / 2f - haloPad,
            cy - plateHeight / 2f - haloPad,
            cx + plateWidth / 2f + haloPad,
            cy + plateHeight / 2f + haloPad
        )
        val innerPlate = RectF(
            cx - plateWidth / 2f,
            cy - plateHeight / 2f,
            cx + plateWidth / 2f,
            cy + plateHeight / 2f
        )

        val cornerRadius = (plateHeight * 0.22f).coerceAtLeast(4f)

        // Clean white separation ring so adjacent QR modules never merge visually with dark navy plate
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = qrBgColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(outerHalo, cornerRadius + haloPad * 0.5f, cornerRadius + haloPad * 0.5f, haloPaint)

        // Clean white brand plate for transparent official logo emblem
        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(innerPlate, cornerRadius, cornerRadius, platePaint)

        // Subtle slate rim matching the emblem primary tone
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2C4B59")
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.004f).coerceAtLeast(1.2f)
        }
        canvas.drawRoundRect(innerPlate, cornerRadius, cornerRadius, rimPaint)

        // Crisp proportional emblem centered inside navy plate
        val innerPadX = plateWidth * 0.10f
        val innerPadY = (plateHeight - (plateWidth - innerPadX * 2f) * emblemAspect) / 2f
        val emblemDest = RectF(
            innerPlate.left + innerPadX,
            innerPlate.top + innerPadY,
            innerPlate.right - innerPadX,
            innerPlate.bottom - innerPadY
        )
        val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(emblem, null, emblemDest, emblemPaint)
    }
}
