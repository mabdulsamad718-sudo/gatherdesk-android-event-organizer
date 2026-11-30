package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.EventConfigEntity
import com.example.data.local.PassEntity
import com.example.data.local.StudentEntity
import com.example.data.model.EventCategory
import com.example.data.model.PassStatus
import com.example.data.model.PassVariant
import com.example.pass.GuidelineNumberingStyle
import com.example.pass.PassDesignSpec
import com.example.pass.PassElementSpec
import com.example.pass.PassElementType
import com.example.pass.PassFontFamily
import com.example.pass.PassFontWeight
import com.example.pass.PassGuidelinesJson
import com.example.pass.PassGuidelinesSpec
import com.example.pass.PassOrientation
import com.example.pass.PassPaletteSpec
import com.example.pass.PassTemplateId
import com.example.pass.PassTextAlign
import com.example.pass.QrContentMode
import com.example.pass.QrFrameStyle
import java.util.Locale

data class PassLayoutBlockBounds(
    val label: String,
    val rect: RectF,
    val renderedText: String
)

data class PassLayoutAudit(
    val frontBlocks: List<PassLayoutBlockBounds>,
    val backBlocks: List<PassLayoutBlockBounds>,
    val qrBox: RectF?,
    val allRenderedTexts: List<String>
) {
    fun hasOverlappingTextBlocks(): Boolean {
        val textBlocks = frontBlocks.filter {
            it.label != PassElementType.LOGO.name && it.label != "status_stamp"
        }
        for (i in textBlocks.indices) {
            for (j in (i + 1) until textBlocks.size) {
                val a = textBlocks[i].rect
                val b = textBlocks[j].rect
                if (RectF.intersects(a, b)) {
                    val interW = minOf(a.right, b.right) - maxOf(a.left, b.left)
                    val interH = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
                    if (interW > 6f && interH > 6f) return true
                }
            }
        }
        return false
    }
}

object PassTemplateRenderer {
    const val PRINT_SCALE = 1.5f

    @Volatile private var displaySerifTypeface: Typeface? = null
    @Volatile private var editorialSansTypeface: Typeface? = null
    @Volatile private var techMonoTypeface: Typeface? = null

    fun resolveSpec(config: EventConfigEntity?): PassDesignSpec {
        return PassDesignSpec.fromJson(config?.passDesignJson) ?: PassDesignSpec()
    }

    fun resolveGuidelines(config: EventConfigEntity?): PassGuidelinesSpec {
        return PassGuidelinesJson.fromJson(config?.guidelinesJson)
    }

    fun resolveQrPayload(pass: PassEntity, spec: PassDesignSpec): String {
        return when (spec.qrContentMode) {
            QrContentMode.ATTENDEE_TOKEN -> pass.qrToken
            QrContentMode.PASS_ID -> pass.passCode
            QrContentMode.CUSTOM_URL -> {
                val base = spec.qrCustomBaseUrl.trim()
                if (base.isBlank()) pass.passCode
                else {
                    val sep = if (base.contains("?")) "&" else "?"
                    "${base.trimEnd('/')}${sep}code=${pass.passCode}"
                }
            }
        }
    }

    private fun resolveTypeface(
        context: Context,
        family: PassFontFamily,
        weight: PassFontWeight
    ): Typeface {
        val base = when (family) {
            PassFontFamily.DISPLAY_SERIF -> {
                displaySerifTypeface ?: runCatching {
                    ResourcesCompat.getFont(context, R.font.bodoni_moda)
                }.getOrNull()?.also { displaySerifTypeface = it } ?: Typeface.SERIF
            }
            PassFontFamily.EDITORIAL_SANS -> {
                editorialSansTypeface ?: runCatching {
                    ResourcesCompat.getFont(context, R.font.hanken_grotesk)
                }.getOrNull()?.also { editorialSansTypeface = it } ?: Typeface.SANS_SERIF
            }
            PassFontFamily.TECH_MONO -> {
                techMonoTypeface ?: runCatching {
                    ResourcesCompat.getFont(context, R.font.jetbrains_mono)
                }.getOrNull()?.also { techMonoTypeface = it } ?: Typeface.MONOSPACE
            }
            PassFontFamily.SYSTEM_SANS -> Typeface.SANS_SERIF
            PassFontFamily.SYSTEM_SERIF -> Typeface.SERIF
        }
        val style = when (weight) {
            PassFontWeight.BOLD, PassFontWeight.SEMIBOLD -> Typeface.BOLD
            else -> Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }

    private fun parseColorSafe(hex: String?, fallbackHex: String): Int {
        return runCatching { Color.parseColor(hex?.trim()) }.getOrElse { Color.parseColor(fallbackHex) }
    }

    private fun toLayoutAlignment(align: PassTextAlign): Layout.Alignment = when (align) {
        PassTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
        PassTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
        PassTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
    }

    private fun contrastTextFor(bgColor: Int): Int {
        val r = Color.red(bgColor) / 255.0
        val g = Color.green(bgColor) / 255.0
        val b = Color.blue(bgColor) / 255.0
        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return if (lum < 0.5) Color.parseColor("#FAF8F4") else Color.parseColor("#111418")
    }

    fun renderPassFrontBitmap(
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        overrideSpec: PassDesignSpec? = null,
        overrideGuidelines: PassGuidelinesSpec? = null
    ): Bitmap {
        val spec = overrideSpec ?: resolveSpec(config)
        val (logicalW, logicalH) = spec.sizePreset.logicalSize(spec.orientation)
        val wPx = (logicalW * PRINT_SCALE).toInt().coerceAtLeast(300)
        val hPx = (logicalH * PRINT_SCALE).toInt().coerceAtLeast(300)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.scale(PRINT_SCALE, PRINT_SCALE)
        drawPassFrontToCanvas(canvas, context, student, pass, config, spec, overrideGuidelines, null)
        canvas.restore()
        return bmp
    }

    fun renderPassBackBitmap(
        context: Context,
        pass: PassEntity,
        config: EventConfigEntity?,
        overrideSpec: PassDesignSpec? = null,
        overrideGuidelines: PassGuidelinesSpec? = null
    ): Bitmap {
        val spec = overrideSpec ?: resolveSpec(config)
        val (logicalW, logicalH) = spec.sizePreset.logicalSize(spec.orientation)
        val wPx = (logicalW * PRINT_SCALE).toInt().coerceAtLeast(300)
        val hPx = (logicalH * PRINT_SCALE).toInt().coerceAtLeast(300)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.scale(PRINT_SCALE, PRINT_SCALE)
        drawPassBackToCanvas(canvas, context, pass, config, spec, overrideGuidelines, null)
        canvas.restore()
        return bmp
    }

    fun auditPassLayout(
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        overrideSpec: PassDesignSpec? = null,
        overrideGuidelines: PassGuidelinesSpec? = null
    ): PassLayoutAudit {
        val spec = overrideSpec ?: resolveSpec(config)
        val frontBlocks = mutableListOf<PassLayoutBlockBounds>()
        val backBlocks = mutableListOf<PassLayoutBlockBounds>()
        val dummy = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dummy)
        drawPassFrontToCanvas(canvas, context, student, pass, config, spec, overrideGuidelines, frontBlocks)
        drawPassBackToCanvas(canvas, context, pass, config, spec, overrideGuidelines, backBlocks)
        dummy.recycle()
        val qrRect = frontBlocks.firstOrNull { it.label == PassElementType.QR_CODE.name }?.rect
        val allTexts = (frontBlocks + backBlocks).map { it.renderedText }.filter { it.isNotBlank() }
        return PassLayoutAudit(
            frontBlocks = frontBlocks,
            backBlocks = backBlocks,
            qrBox = qrRect,
            allRenderedTexts = allTexts
        )
    }

    fun drawPassFrontToCanvas(
        canvas: Canvas,
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        spec: PassDesignSpec = resolveSpec(config),
        overrideGuidelines: PassGuidelinesSpec? = null,
        recorder: MutableList<PassLayoutBlockBounds>? = null
    ) {
        val (w, h) = spec.sizePreset.logicalSize(spec.orientation)
        val pal = spec.effectivePalette()
        val guidelines = overrideGuidelines ?: resolveGuidelines(config)

        drawTemplateBackdrop(canvas, w, h, spec, pal)

        if (spec.includeGatherDeskBranding) {
            GatherDeskBrandAssets.getEmblemBitmap(context)?.let { wm ->
                GatherDeskBrandAssets.drawPassWatermark(
                    canvas = canvas,
                    cardWidth = w,
                    cardHeight = h,
                    emblem = wm,
                    tintHex = pal.accentHex,
                    alphaInt = 18
                )
            }
        }

        val customLogo = GatherDeskBrandAssets.loadCustomLogoBitmap(config?.customLogoPath)
        val textMap = buildElementTextMap(student, pass, config, guidelines)

        val sorted = spec.elements.sortedBy { it.zIndex }
        for (el in sorted) {
            if (!el.visible) continue
            if (el.type == PassElementType.QR_CODE && !spec.qrEnabled) continue
            if (el.type == PassElementType.GUIDELINES_BLOCK && !guidelines.showOnFront) continue
            if (el.type == PassElementType.LOGO && customLogo == null) continue

            val rect = resolveElementRect(el, spec, guidelines, w, h)
            when (el.type) {
                PassElementType.LOGO -> {
                    if (customLogo != null && !customLogo.isRecycled) {
                        drawAspectFitBitmap(canvas, customLogo, rect, el.alignment)
                        recorder?.add(PassLayoutBlockBounds(el.type.name, RectF(rect), ""))
                    }
                }
                PassElementType.QR_CODE -> {
                    drawQrBlock(canvas, rect, pass, spec, pal, context, el, recorder)
                }
                PassElementType.GUIDELINES_BLOCK -> {
                    val items = guidelines.items.filter { it.showOnPass && it.text.isNotBlank() }
                    if (items.isNotEmpty()) {
                        val lines = items.take(3).mapIndexed { idx, item ->
                            formatGuidelineLine(idx, item.text, guidelines.numberingStyle)
                        }.joinToString("\n")
                        drawTextElement(
                            canvas = canvas,
                            context = context,
                            el = el,
                            rect = rect,
                            text = lines,
                            pal = pal,
                            inModernHeader = false,
                            maxLines = 4,
                            recorder = recorder
                        )
                    }
                }
                else -> {
                    val content = textMap[el.type].orEmpty()
                    if (content.isNotBlank()) {
                        val inModernHeader = spec.templateId == PassTemplateId.MODERN_VERTICAL &&
                            el.yRatio < 0.20f &&
                            (el.type == PassElementType.EVENT_TITLE || el.type == PassElementType.EVENT_SUBTITLE)
                        val maxLines = when (el.type) {
                            PassElementType.ATTENDEE_NAME, PassElementType.SCHEDULE_VENUE -> 2
                            PassElementType.ATTENDEE_META, PassElementType.EVENT_TITLE -> 2
                            else -> 1
                        }
                        drawTextElement(
                            canvas = canvas,
                            context = context,
                            el = el,
                            rect = rect,
                            text = content,
                            pal = pal,
                            inModernHeader = inModernHeader,
                            maxLines = maxLines,
                            recorder = recorder
                        )
                    }
                }
            }
        }
    }

    fun drawPassBackToCanvas(
        canvas: Canvas,
        context: Context,
        pass: PassEntity,
        config: EventConfigEntity?,
        spec: PassDesignSpec = resolveSpec(config),
        overrideGuidelines: PassGuidelinesSpec? = null,
        recorder: MutableList<PassLayoutBlockBounds>? = null
    ) {
        val (w, h) = spec.sizePreset.logicalSize(spec.orientation)
        val pal = spec.effectivePalette()
        val guidelines = overrideGuidelines ?: resolveGuidelines(config)

        val bg = parseColorSafe(pal.backgroundHex, "#F8F6F1")
        val surface = parseColorSafe(pal.surfaceHex, "#FFFFFF")
        val accent = parseColorSafe(pal.accentHex, "#B89B62")
        val border = parseColorSafe(pal.borderHex, "#D7CCB4")
        val textCol = parseColorSafe(pal.textHex, "#171A21")
        val mutedCol = parseColorSafe(pal.mutedTextHex, "#525866")

        canvas.drawColor(bg)
        val outer = RectF(18f, 18f, w - 18f, h - 18f)
        canvas.drawRoundRect(outer, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = accent
        })

        val padX = w * 0.055f
        var curY = h * 0.075f
        val customLogo = GatherDeskBrandAssets.loadCustomLogoBitmap(config?.customLogoPath)
        val headerLeft = if (customLogo != null && !customLogo.isRecycled) {
            val logoSize = minOf(w, h) * 0.11f
            drawAspectFitBitmap(canvas, customLogo, RectF(padX, curY, padX + logoSize, curY + logoSize), PassTextAlign.LEFT)
            padX + logoSize + 16f
        } else {
            padX
        }

        val eventTitle = config?.eventTitle?.trim()?.takeIf { it.isNotBlank() } ?: "Your Event Name"
        val headerTag = "${eventTitle.uppercase(Locale.US)} — EVENT GUIDELINES"
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            typeface = resolveTypeface(context, PassFontFamily.TECH_MONO, PassFontWeight.BOLD)
            letterSpacing = 0.06f
        }
        val headerW = (w - headerLeft - padX).toInt().coerceAtLeast(120)
        val headerLayout = buildFittingLayout(headerTag, headerPaint, headerW, 1, 15f, 11f)
        curY = drawLayoutAndRecord(canvas, headerLayout, headerLeft, curY, "back_header", headerTag, recorder) + 4f

        val refText = "Pass Code: ${pass.passCode}"
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedCol
            typeface = resolveTypeface(context, PassFontFamily.TECH_MONO, PassFontWeight.MEDIUM)
        }
        val refLayout = buildFittingLayout(refText, refPaint, headerW, 1, 13.5f, 10.5f)
        curY = drawLayoutAndRecord(canvas, refLayout, headerLeft, curY, "back_pass_ref", refText, recorder) + 14f

        canvas.drawLine(padX, curY, w - padX, curY, Paint().apply {
            color = border
            strokeWidth = 1.4f
        })
        curY += 16f

        val visibleItems = if (guidelines.showOnBack) {
            guidelines.items.filter { it.showOnPass && it.text.isNotBlank() }
        } else {
            emptyList()
        }

        val closingSpace = if (guidelines.closingNote.isNotBlank()) 46f else 18f
        val cardBottom = (h - padX * 0.65f - closingSpace).coerceAtLeast(curY + 80f)
        val cardRect = RectF(padX, curY, w - padX, cardBottom)
        canvas.drawRoundRect(cardRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
        canvas.drawRoundRect(cardRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
            color = border
        })

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textCol
            typeface = resolveTypeface(context, PassFontFamily.EDITORIAL_SANS, PassFontWeight.NORMAL)
        }
        val innerPad = 18f
        val availW = (cardRect.width() - innerPad * 2f).toInt().coerceAtLeast(100)
        val align = toLayoutAlignment(guidelines.alignment)
        var rowY = cardRect.top + innerPad

        if (visibleItems.isEmpty()) {
            val emptyMsg = config?.registrationInstructions?.takeIf { it.isNotBlank() }
                ?: "Present this pass at the venue entrance for verification."
            val layout = buildFittingLayout(emptyMsg, bodyPaint, availW, 4, guidelines.fontSizeSp, 11.5f, alignment = align)
            drawLayoutAndRecord(canvas, layout, cardRect.left + innerPad, rowY, "back_empty_note", emptyMsg, recorder)
        } else {
            val maxItems = if (spec.orientation == PassOrientation.VERTICAL) 8 else 6
            visibleItems.take(maxItems).forEachIndexed { idx, item ->
                if (rowY > cardRect.bottom - 24f) return@forEachIndexed
                val line = formatGuidelineLine(idx, item.text, guidelines.numberingStyle)
                val layout = buildFittingLayout(
                    line,
                    bodyPaint,
                    availW,
                    2,
                    guidelines.fontSizeSp.coerceIn(11f, 20f),
                    11f,
                    lineSpacingExtra = 3f,
                    alignment = align
                )
                rowY = drawLayoutAndRecord(canvas, layout, cardRect.left + innerPad, rowY, "rule_${idx + 1}", line, recorder) + 10f
            }
        }

        if (guidelines.closingNote.isNotBlank()) {
            val closingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textCol
                typeface = resolveTypeface(context, PassFontFamily.DISPLAY_SERIF, PassFontWeight.BOLD)
            }
            val closingLayout = buildFittingLayout(
                guidelines.closingNote,
                closingPaint,
                (w - padX * 2f).toInt().coerceAtLeast(100),
                2,
                15f,
                11.5f,
                alignment = Layout.Alignment.ALIGN_CENTER
            )
            drawLayoutAndRecord(canvas, closingLayout, padX, cardBottom + 10f, "back_closing", guidelines.closingNote, recorder)
        }
    }

    fun drawSeparateGuidelinesPageToCanvas(
        canvas: Canvas,
        context: Context,
        config: EventConfigEntity?,
        guidelines: PassGuidelinesSpec,
        spec: PassDesignSpec
    ) {
        val w = 595f
        val h = 842f
        val pal = spec.effectivePalette()
        val primary = parseColorSafe(pal.primaryHex, "#1C2434")
        val accent = parseColorSafe(pal.accentHex, "#B89B62")
        val textCol = Color.parseColor("#1A1D24")
        val mutedCol = Color.parseColor("#555C68")

        canvas.drawColor(Color.WHITE)
        canvas.drawRect(0f, 0f, w, 96f, Paint().apply { color = primary })
        canvas.drawLine(0f, 96f, w, 96f, Paint().apply { color = accent; strokeWidth = 2.5f })

        val headerTextColor = contrastTextFor(primary)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerTextColor
            textSize = 19f
            typeface = resolveTypeface(context, PassFontFamily.DISPLAY_SERIF, PassFontWeight.BOLD)
        }
        val eventTitle = config?.eventTitle?.trim()?.takeIf { it.isNotBlank() } ?: "Your Event Name"
        canvas.drawText("$eventTitle — Guidelines", 36f, 44f, titlePaint)
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerTextColor
            alpha = 210
            textSize = 10.5f
            typeface = resolveTypeface(context, PassFontFamily.EDITORIAL_SANS, PassFontWeight.NORMAL)
        }
        canvas.drawText(DateTimeUtils.formatScheduleSummary(config), 36f, 68f, subPaint)

        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textCol
            typeface = resolveTypeface(context, PassFontFamily.EDITORIAL_SANS, PassFontWeight.NORMAL)
        }
        var y = 132f
        val maxW = (w - 72f).toInt()
        guidelines.items.filter { it.text.isNotBlank() }.forEachIndexed { idx, item ->
            if (y > h - 90f) return@forEachIndexed
            val line = formatGuidelineLine(idx, item.text, guidelines.numberingStyle)
            val layout = buildFittingLayout(line, itemPaint, maxW, 4, 12.5f, 10.5f, lineSpacingExtra = 3f)
            canvas.save()
            canvas.translate(36f, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 14f
        }

        if (guidelines.closingNote.isNotBlank() && y < h - 60f) {
            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedCol
                typeface = resolveTypeface(context, PassFontFamily.DISPLAY_SERIF, PassFontWeight.BOLD)
            }
            val noteLayout = buildFittingLayout(guidelines.closingNote, notePaint, maxW, 3, 12f, 10f)
            canvas.save()
            canvas.translate(36f, y + 10f)
            noteLayout.draw(canvas)
            canvas.restore()
        }
    }

    private fun formatGuidelineLine(idx: Int, text: String, style: GuidelineNumberingStyle): String {
        val clean = text.trim()
        return when (style) {
            GuidelineNumberingStyle.NUMERIC -> "${idx + 1}. $clean"
            GuidelineNumberingStyle.ZERO_PADDED -> "${(idx + 1).toString().padStart(2, '0')}. $clean"
            GuidelineNumberingStyle.BULLET -> "• $clean"
            GuidelineNumberingStyle.NONE -> clean
        }
    }

    private fun drawTemplateBackdrop(
        canvas: Canvas,
        w: Float,
        h: Float,
        spec: PassDesignSpec,
        pal: PassPaletteSpec
    ) {
        val bg = parseColorSafe(pal.backgroundHex, "#F8F6F1")
        val surface = parseColorSafe(pal.surfaceHex, "#FFFFFF")
        val primary = parseColorSafe(pal.primaryHex, "#1C2434")
        val accent = parseColorSafe(pal.accentHex, "#B89B62")
        val border = parseColorSafe(pal.borderHex, "#D7CCB4")

        canvas.drawColor(bg)

        when (spec.templateId) {
            PassTemplateId.LUXURY_HORIZONTAL, PassTemplateId.LUXURY_VERTICAL -> {
                val outer = RectF(16f, 16f, w - 16f, h - 16f)
                val inner = RectF(28f, 28f, w - 28f, h - 28f)
                canvas.drawRoundRect(outer, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.6f; color = accent
                })
                canvas.drawRoundRect(inner, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.1f; color = border
                })
                // Corner diamond ornaments
                val diamondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.FILL }
                listOf(40f to 40f, (w - 40f) to 40f, 40f to (h - 40f), (w - 40f) to (h - 40f)).forEach { (cx, cy) ->
                    val r = 5f
                    val path = Path().apply {
                        moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close()
                    }
                    canvas.drawPath(path, diamondPaint)
                }
            }
            PassTemplateId.MINIMAL_HORIZONTAL -> {
                canvas.drawRect(RectF(0f, 0f, w, 6f), Paint().apply { color = primary })
                canvas.drawRoundRect(RectF(18f, 18f, w - 18f, h - 18f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1f; color = border
                })
            }
            PassTemplateId.MODERN_VERTICAL -> {
                val headerH = if (spec.orientation == PassOrientation.VERTICAL) h * 0.19f else h * 0.28f
                canvas.drawRect(RectF(0f, 0f, w, headerH), Paint().apply { color = primary })
                canvas.drawRect(RectF(0f, headerH, w, headerH + 4f), Paint().apply { color = accent })
                canvas.drawRoundRect(RectF(14f, 14f, w - 14f, h - 14f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.4f; color = border
                })
            }
            PassTemplateId.PREMIUM_EVENT_TICKET -> {
                val outer = RectF(16f, 16f, w - 16f, h - 16f)
                canvas.drawRoundRect(outer, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.2f; color = accent
                })
                if (spec.showPerforationLine && spec.qrEnabled) {
                    val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accent; alpha = 175; strokeWidth = 1.8f
                        pathEffect = DashPathEffect(floatArrayOf(8f, 7f), 0f)
                    }
                    if (spec.orientation == PassOrientation.HORIZONTAL) {
                        val splitX = w * 0.72f
                        canvas.drawLine(splitX, 34f, splitX, h - 34f, perfPaint)
                        // Ticket notches
                        canvas.drawCircle(splitX, 16f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
                        canvas.drawCircle(splitX, h - 16f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
                    } else {
                        val splitY = h * 0.72f
                        canvas.drawLine(34f, splitY, w - 34f, splitY, perfPaint)
                    }
                }
                // Main attendee info card container
                val cardW = if (spec.orientation == PassOrientation.HORIZONTAL && spec.qrEnabled) w * 0.65f else w * 0.90f
                val cardTop = if (spec.orientation == PassOrientation.HORIZONTAL) h * 0.38f else h * 0.36f
                val cardBottom = if (spec.orientation == PassOrientation.HORIZONTAL) h * 0.73f else h * 0.66f
                val infoCard = RectF(w * 0.045f, cardTop, w * 0.045f + cardW, cardBottom)
                canvas.drawRoundRect(infoCard, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
                canvas.drawRoundRect(infoCard, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.1f; color = border
                })
            }
            else -> { // CLASSIC_HORIZONTAL / CLASSIC_VERTICAL
                val outer = RectF(16f, 16f, w - 16f, h - 16f)
                canvas.drawRoundRect(outer, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.8f; color = accent
                })
                val cardRect = RectF(w * 0.04f, h * 0.36f, if (spec.orientation == PassOrientation.HORIZONTAL && spec.qrEnabled) w * 0.68f else w * 0.96f, h * 0.71f)
                canvas.drawRoundRect(cardRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
                canvas.drawRoundRect(cardRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1f; color = border
                })
            }
        }
    }

    private fun resolveElementRect(
        el: PassElementSpec,
        spec: PassDesignSpec,
        guidelines: PassGuidelinesSpec,
        cardW: Float,
        cardH: Float
    ): RectF {
        var xRatio = el.xRatio
        var yRatio = el.yRatio
        var wRatio = el.widthRatio
        var hRatio = el.heightRatio

        // When QR is disabled, reclaim horizontal stub space for standard horizontal content blocks
        if (!spec.qrEnabled && spec.orientation == PassOrientation.HORIZONTAL && el.type != PassElementType.QR_CODE) {
            if (xRatio + wRatio <= 0.71f && wRatio >= 0.38f) {
                wRatio = (0.94f - xRatio).coerceAtLeast(wRatio)
            } else if (el.type == PassElementType.PASS_CODE || el.type == PassElementType.REGISTRATION_FEE) {
                xRatio = (xRatio + 0.16f).coerceAtMost(0.95f - wRatio)
            }
        }

        // If Guidelines are explicitly enabled on front, keep Schedule compact above Guidelines
        if (guidelines.showOnFront && el.type == PassElementType.SCHEDULE_VENUE && yRatio >= 0.70f) {
            hRatio = minOf(hRatio, 0.085f)
        }
        if (guidelines.showOnFront && el.type == PassElementType.GUIDELINES_BLOCK && yRatio >= 0.70f) {
            yRatio = maxOf(yRatio, 0.835f)
            hRatio = (0.955f - yRatio).coerceAtLeast(0.08f)
        }

        val left = xRatio * cardW
        val top = yRatio * cardH
        return RectF(left, top, left + wRatio * cardW, top + hRatio * cardH)
    }

    private fun buildElementTextMap(
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        guidelines: PassGuidelinesSpec
    ): Map<PassElementType, String> {
        val eventTitle = config?.eventTitle?.trim()?.takeIf { it.isNotBlank() } ?: "Your Event Name"
        val categoryLabel = config?.eventCategory?.let { EventCategory.fromStored(it).displayName }.orEmpty()
        val subtitle = config?.eventDescription?.trim()?.takeIf { it.isNotBlank() } ?: categoryLabel

        val orgParts = listOfNotNull(
            config?.organizingOrg?.trim()?.takeIf { it.isNotBlank() },
            config?.organizingTeam?.trim()?.takeIf { it.isNotBlank() }
        )
        val organizerText = when {
            orgParts.isNotEmpty() -> orgParts.joinToString(" · ")
            config?.organizerAttribution?.isNotBlank() == true -> config.organizerAttribution.trim()
            else -> ""
        }

        val attendeeName = student.fullName.trim().ifBlank { "Attendee" }
        val metaParts = listOfNotNull(
            student.organization.trim().takeIf { it.isNotBlank() },
            student.roleOrGroup.trim().takeIf { it.isNotBlank() } ?: student.department.trim().takeIf { it.isNotBlank() && it != "General" },
            student.registrationNumber.trim().takeIf { it.isNotBlank() }?.let { "ID: $it" }
        )
        val attendeeMeta = metaParts.joinToString(" · ")

        val currency = config?.currencyCode ?: "USD"
        val feeText = when {
            config == null -> ""
            config.isFreeEvent && config.registrationFeeMinor <= 0L -> "FREE ADMISSION"
            config.registrationFeeMinor > 0L -> CurrencyUtils.formatMinorUnits(config.registrationFeeMinor, currency)
            student.amountPaidPaisa > 0L -> CurrencyUtils.formatMinorUnits(student.amountPaidPaisa, currency)
            else -> ""
        }

        val schedule = DateTimeUtils.formatScheduleSummary(config)
        val venueParts = listOfNotNull(
            config?.venue?.trim()?.takeIf { it.isNotBlank() },
            config?.venueAddress?.trim()?.takeIf { it.isNotBlank() },
            listOfNotNull(
                config?.venueCity?.trim()?.takeIf { it.isNotBlank() },
                config?.venueCountry?.trim()?.takeIf { it.isNotBlank() }
            ).joinToString(", ").takeIf { it.isNotBlank() }
        )
        val venueLine = if (venueParts.isEmpty()) "Venue: To Be Announced" else venueParts.joinToString(" · ")

        val variantTag = if (pass.variant == PassVariant.VIP.name) " · VIP" else ""
        val passCodeText = "${pass.passCode}$variantTag"

        return mapOf(
            PassElementType.EVENT_TITLE to eventTitle,
            PassElementType.EVENT_SUBTITLE to subtitle,
            PassElementType.ORGANIZER_INFO to organizerText,
            PassElementType.ATTENDEE_NAME to attendeeName,
            PassElementType.ATTENDEE_META to attendeeMeta,
            PassElementType.REGISTRATION_FEE to feeText,
            PassElementType.PASS_CODE to passCodeText,
            PassElementType.SCHEDULE_VENUE to "$schedule\n$venueLine"
        )
    }

    private fun drawTextElement(
        canvas: Canvas,
        context: Context,
        el: PassElementSpec,
        rect: RectF,
        text: String,
        pal: PassPaletteSpec,
        inModernHeader: Boolean,
        maxLines: Int,
        recorder: MutableList<PassLayoutBlockBounds>?
    ) {
        val defaultColor = when {
            inModernHeader -> contrastTextFor(parseColorSafe(pal.primaryHex, "#1C2434"))
            el.type == PassElementType.EVENT_SUBTITLE || el.type == PassElementType.ORGANIZER_INFO ->
                parseColorSafe(pal.secondaryHex, "#8A6C35")
            el.type == PassElementType.ATTENDEE_META || el.type == PassElementType.GUIDELINES_BLOCK ->
                parseColorSafe(pal.mutedTextHex, "#525866")
            else -> parseColorSafe(pal.textHex, "#171A21")
        }
        val colorInt = if (!el.textColorHex.isNullOrBlank()) {
            parseColorSafe(el.textColorHex, pal.textHex)
        } else {
            defaultColor
        }

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            typeface = resolveTypeface(context, el.fontFamily, el.fontWeight)
        }
        val maxW = rect.width().toInt().coerceAtLeast(36)
        val layout = buildFittingLayout(
            text = text,
            basePaint = paint,
            maxWidthPx = maxW,
            maxLines = maxLines,
            startTextSize = el.fontSizeSp,
            minTextSize = (el.fontSizeSp * 0.6f).coerceAtLeast(8.5f),
            lineSpacingExtra = el.spacingDp.coerceAtLeast(1f),
            alignment = toLayoutAlignment(el.alignment)
        )
        drawLayoutAndRecord(canvas, layout, rect.left, rect.top, el.type.name, text, recorder)
    }

    private fun drawQrBlock(
        canvas: Canvas,
        rect: RectF,
        pass: PassEntity,
        spec: PassDesignSpec,
        pal: PassPaletteSpec,
        context: Context,
        el: PassElementSpec,
        recorder: MutableList<PassLayoutBlockBounds>?
    ) {
        val qrSize = minOf(rect.width(), rect.height() * 0.86f).coerceAtLeast(48f)
        val qrLeft = rect.centerX() - qrSize / 2f
        val qrTop = rect.top + 4f
        val qrBox = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)

        val frameBg = parseColorSafe(pal.qrCardBgHex, "#FFFFFF")
        val accent = parseColorSafe(pal.accentHex, "#B89B62")
        val qrFg = parseColorSafe(pal.qrForegroundHex, "#111827")
        val qrBg = parseColorSafe(pal.qrBackgroundHex, "#FFFFFF")

        when (spec.qrFrameStyle) {
            QrFrameStyle.NONE -> Unit
            QrFrameStyle.CLEAN_CARD -> {
                canvas.drawRoundRect(qrBox, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frameBg })
            }
            QrFrameStyle.BORDERED_FRAME, QrFrameStyle.ACCENT_BADGE -> {
                canvas.drawRoundRect(qrBox, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frameBg })
                canvas.drawRoundRect(qrBox, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2f; color = accent
                })
            }
        }

        val payload = resolveQrPayload(pass, spec)
        val qrBmp = QrCodeGenerator.generateQrBitmap(
            content = payload,
            sizePx = 540,
            foregroundColor = qrFg,
            backgroundColor = qrBg,
            centerEmblem = null
        )
        val pad = if (spec.qrFrameStyle == QrFrameStyle.NONE) 0f else (qrSize * 0.055f).coerceAtLeast(6f)
        val dest = RectF(qrBox.left + pad, qrBox.top + pad, qrBox.right - pad, qrBox.bottom - pad)
        canvas.drawBitmap(qrBmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))

        if (pass.status != PassStatus.ACTIVE.name) {
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 180, 60, 60)
                textSize = (qrSize * 0.16f).coerceIn(18f, 40f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.save()
            canvas.rotate(-22f, qrBox.centerX(), qrBox.centerY())
            canvas.drawText(pass.status, qrBox.centerX(), qrBox.centerY() + 10f, stampPaint)
            canvas.restore()
        }

        recorder?.add(PassLayoutBlockBounds(PassElementType.QR_CODE.name, RectF(qrBox), payload))

        if (spec.qrFrameStyle == QrFrameStyle.ACCENT_BADGE && rect.bottom - qrBox.bottom >= 22f) {
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = parseColorSafe(pal.secondaryHex, "#8A6C35")
                typeface = resolveTypeface(context, el.fontFamily, PassFontWeight.BOLD)
            }
            val labelLayout = buildFittingLayout(
                "SCAN AT ENTRY",
                labelPaint,
                rect.width().toInt().coerceAtLeast(40),
                1,
                11.5f,
                9f,
                alignment = Layout.Alignment.ALIGN_CENTER
            )
            drawLayoutAndRecord(canvas, labelLayout, rect.left, qrBox.bottom + 6f, "qr_caption", "SCAN AT ENTRY", recorder)
        }
    }

    private fun drawAspectFitBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        box: RectF,
        align: PassTextAlign
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = minOf(box.width() / bw, box.height() / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = when (align) {
            PassTextAlign.LEFT -> box.left
            PassTextAlign.CENTER -> box.left + (box.width() - drawW) / 2f
            PassTextAlign.RIGHT -> box.right - drawW
        }
        val top = box.top + (box.height() - drawH) / 2f
        val dest = RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(bitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun buildFittingLayout(
        text: String,
        basePaint: TextPaint,
        maxWidthPx: Int,
        maxLines: Int,
        startTextSize: Float,
        minTextSize: Float,
        lineSpacingExtra: Float = 2f,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        var size = startTextSize
        while (size >= minTextSize) {
            val probePaint = TextPaint(basePaint).apply { textSize = size }
            val probe = StaticLayout.Builder
                .obtain(text, 0, text.length, probePaint, maxWidthPx)
                .setAlignment(alignment)
                .setLineSpacing(lineSpacingExtra, 1.0f)
                .setIncludePad(false)
                .build()
            if (probe.lineCount <= maxLines) {
                return probe
            }
            size -= 1.25f
        }
        val finalPaint = TextPaint(basePaint).apply { textSize = minTextSize }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, finalPaint, maxWidthPx)
            .setAlignment(alignment)
            .setLineSpacing(lineSpacingExtra, 1.0f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun drawLayoutAndRecord(
        canvas: Canvas,
        layout: StaticLayout,
        x: Float,
        y: Float,
        label: String,
        renderedText: String,
        recorder: MutableList<PassLayoutBlockBounds>?
    ): Float {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        val height = layout.height.toFloat()
        recorder?.add(
            PassLayoutBlockBounds(
                label = label,
                rect = RectF(x, y, x + layout.width.toFloat(), y + height),
                renderedText = renderedText
            )
        )
        return y + height
    }
}
