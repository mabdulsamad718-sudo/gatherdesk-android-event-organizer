package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.EventConfigEntity
import com.example.security.SecurityUtils
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ReportSection(
    val heading: String,
    val rows: List<Pair<String, String>>
)

object ReportPdfExporter {
    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842

    fun exportReportPdf(
        context: Context,
        title: String,
        subtitle: String,
        generatedBy: String,
        config: EventConfigEntity?,
        sections: List<ReportSection>
    ): File {
        val dir = File(context.cacheDir, "exported_reports").apply { mkdirs() }
        val safeTitle = title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
        val outFile = File(dir, "gatherdesk_${safeTitle}_${System.currentTimeMillis()}.pdf")

        val doc = PdfDocument()
        val nowStr = DateTimeUtils.formatDateTime(
            System.currentTimeMillis(),
            config?.eventTimezone,
            use24Hour = config?.use24HourTime == true,
            dateStyle = DateFormatPreference.fromStored(config?.dateFormatStyle)
        )
        val tzShort = DateTimeUtils.shortTimezoneAbbreviation(config?.eventTimezone)
        val checksum = SecurityUtils.sha256Hex(
            sections.joinToString("|") { s -> s.heading + ":" + s.rows.joinToString(",") { "${it.first}=${it.second}" } }
        )

        val bgPaint = Paint().apply { color = Color.parseColor("#FFFFFF") }
        val headerNavyPaint = Paint().apply { color = Color.parseColor("#111827") }
        val rowEvenPaint = Paint().apply { color = Color.parseColor("#F8F6F1") }
        val rowOddPaint = Paint().apply { color = Color.parseColor("#F2EFE8") }
        val champagnePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8C49A")
            textSize = 10f
            typeface = Typeface.MONOSPACE
        }
        val goldInkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A6C35")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8F6F1")
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E7E2D8")
            textSize = 9f
            typeface = Typeface.SANS_SERIF
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#20242C")
            textSize = 10.2f
            typeface = Typeface.SANS_SERIF
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B6E75")
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 10.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E8E4DC")
            strokeWidth = 1f
        }
        val goldLinePaint = Paint().apply {
            color = Color.parseColor("#B89B62")
            strokeWidth = 1.5f
        }

        val logoBitmap = GatherDeskBrandAssets.loadCustomLogoBitmap(config?.customLogoPath)
            ?: GatherDeskBrandAssets.getFullLogoBitmap(context)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        try {
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

            fun drawHeader() {
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 132f, headerNavyPaint)
                canvas.drawLine(0f, 132f, PAGE_WIDTH.toFloat(), 132f, goldLinePaint)
                if (logoBitmap != null && !logoBitmap.isRecycled) {
                    val aspect = logoBitmap.height.toFloat() / logoBitmap.width.toFloat().coerceAtLeast(1f)
                    val maxDim = 56f
                    val logoW = if (aspect > 1f) maxDim / aspect else maxDim
                    val logoH = if (aspect > 1f) maxDim else maxDim * aspect
                    val left = PAGE_WIDTH - 36f - logoW
                    val top = 36f + (maxDim - logoH) / 2f
                    val badgeRect = RectF(left - 4f, top - 4f, left + logoW + 4f, top + logoH + 4f)
                    canvas.drawRoundRect(badgeRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                    })
                    canvas.drawBitmap(
                        logoBitmap,
                        null,
                        RectF(left, top, left + logoW, top + logoH),
                        bmpPaint
                    )
                }
                val eventLabel = config?.eventTitle?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.US) ?: "EVENT REPORT"
                canvas.drawText("GATHERDESK · $eventLabel", 36f, 38f, champagnePaint)
                canvas.drawText(title, 36f, 66f, headerTitlePaint)
                canvas.drawText(subtitle, 36f, 84f, headerSubPaint)
                val attr = listOfNotNull(
                    config?.organizingOrg?.trim()?.takeIf { it.isNotBlank() }
                        ?: config?.organizerAttribution?.trim()?.takeIf { it.isNotBlank() },
                    config?.venue?.trim()?.takeIf { it.isNotBlank() }?.let { "Venue: $it" },
                    listOfNotNull(
                        config?.venueCity?.trim()?.takeIf { it.isNotBlank() },
                        config?.venueCountry?.trim()?.takeIf { it.isNotBlank() }
                    ).joinToString(", ").takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { "Event Summary" }
                canvas.drawText(attr, 36f, 99f, headerSubPaint)
                canvas.drawText("Generated: $nowStr $tzShort · By: $generatedBy", 36f, 114f, headerSubPaint)
            }

            drawHeader()
            var y = 160f

            fun newPageIfNeeded(requiredHeight: Float) {
                if (y + requiredHeight > PAGE_HEIGHT - 64f) {
                    canvas.drawLine(36f, PAGE_HEIGHT - 44f, PAGE_WIDTH - 36f, PAGE_HEIGHT - 44f, linePaint)
                    canvas.drawText("Page $pageNum · SHA-256: ${checksum.take(24)}...", 36f, PAGE_HEIGHT - 24f, mutedPaint)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 54f, headerNavyPaint)
                    canvas.drawLine(0f, 54f, PAGE_WIDTH.toFloat(), 54f, goldLinePaint)
                    if (logoBitmap != null && !logoBitmap.isRecycled) {
                        val logoW = 28f
                        val logoH = logoW * (logoBitmap.height.toFloat() / logoBitmap.width.toFloat().coerceAtLeast(1f))
                        val left = PAGE_WIDTH - 36f - logoW
                        val top = 12f
                        canvas.drawRoundRect(
                            RectF(left - 2f, top - 2f, left + logoW + 2f, top + logoH + 2f),
                            6f,
                            6f,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                        )
                        canvas.drawBitmap(logoBitmap, null, RectF(left, top, left + logoW, top + logoH), bmpPaint)
                    }
                    canvas.drawText("GATHERDESK · $title (Cont.)", 36f, 33f, champagnePaint)
                    y = 80f
                }
            }

            sections.forEach { section ->
                newPageIfNeeded(48f)
                canvas.drawText(section.heading.uppercase(Locale.US), 36f, y, goldInkPaint)
                y += 14f
                val rows = section.rows.ifEmpty { listOf("Status" to "No records in current scope") }
                rows.forEachIndexed { idx, (k, v) ->
                    newPageIfNeeded(24f)
                    canvas.drawRect(36f, y - 13f, PAGE_WIDTH - 36f, y + 6f, if (idx % 2 == 0) rowEvenPaint else rowOddPaint)
                    canvas.drawText(k.take(52), 44f, y, bodyPaint)
                    canvas.drawText(v.take(36), PAGE_WIDTH - 44f, y, valuePaint)
                    y += 20f
                }
                y += 14f
            }

            canvas.drawLine(36f, PAGE_HEIGHT - 44f, PAGE_WIDTH - 36f, PAGE_HEIGHT - 44f, linePaint)
            canvas.drawText("Page $pageNum · Integrity SHA-256: $checksum", 36f, PAGE_HEIGHT - 24f, mutedPaint)
            doc.finishPage(page)

            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
        return outFile
    }
}
