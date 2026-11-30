package com.example.pass

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
enum class PassOrientation(val displayName: String) {
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical")
}

@Serializable
enum class PassSizePreset(
    val displayName: String,
    val baseLongSide: Float,
    val baseShortSide: Float
) {
    TICKET_2_4("2.4:1 Wide Ticket", 1440f, 600f),
    BADGE_1_6("1.6:1 Conference Badge", 1200f, 750f),
    CARD_3_5_X_2("3.5\" × 2\" Card", 1050f, 600f),
    PORTRAIT_2_3("2:3 Portrait Badge", 1200f, 800f),
    A6_CARD("A6 Event Card", 1244f, 880f);

    fun logicalSize(orientation: PassOrientation): Pair<Float, Float> {
        return when (orientation) {
            PassOrientation.HORIZONTAL -> baseLongSide to baseShortSide
            PassOrientation.VERTICAL -> baseShortSide to baseLongSide
        }
    }
}

@Serializable
enum class PassTemplateId(
    val displayName: String,
    val defaultOrientation: PassOrientation,
    val defaultSize: PassSizePreset,
    val summary: String
) {
    CLASSIC_HORIZONTAL(
        displayName = "Classic Horizontal",
        defaultOrientation = PassOrientation.HORIZONTAL,
        defaultSize = PassSizePreset.BADGE_1_6,
        summary = "Structured horizontal credential with crisp hairline border and clear attendee panel"
    ),
    LUXURY_HORIZONTAL(
        displayName = "Luxury Horizontal",
        defaultOrientation = PassOrientation.HORIZONTAL,
        defaultSize = PassSizePreset.BADGE_1_6,
        summary = "Double-framed invitation style with ornamental corner accents and centered typography"
    ),
    MINIMAL_HORIZONTAL(
        displayName = "Minimal Horizontal",
        defaultOrientation = PassOrientation.HORIZONTAL,
        defaultSize = PassSizePreset.CARD_3_5_X_2,
        summary = "Clean Swiss editorial grid with open whitespace and understated accent line"
    ),
    CLASSIC_VERTICAL(
        displayName = "Classic Vertical",
        defaultOrientation = PassOrientation.VERTICAL,
        defaultSize = PassSizePreset.PORTRAIT_2_3,
        summary = "Traditional vertical conference lanyard badge with top crest and bottom QR"
    ),
    LUXURY_VERTICAL(
        displayName = "Luxury Vertical",
        defaultOrientation = PassOrientation.VERTICAL,
        defaultSize = PassSizePreset.PORTRAIT_2_3,
        summary = "Double-bordered ceremonial portrait pass with corner diamonds and centered name"
    ),
    MODERN_VERTICAL(
        displayName = "Modern Vertical",
        defaultOrientation = PassOrientation.VERTICAL,
        defaultSize = PassSizePreset.A6_CARD,
        summary = "Bold color-block header bar paired with clean card body and floating QR"
    ),
    PREMIUM_EVENT_TICKET(
        displayName = "Premium Event Ticket",
        defaultOrientation = PassOrientation.HORIZONTAL,
        defaultSize = PassSizePreset.TICKET_2_4,
        summary = "Elongated admission ticket with notched tear-stub perforation and verification stub"
    )
}

@Serializable
@Immutable
data class PassPaletteSpec(
    val backgroundHex: String,
    val surfaceHex: String,
    val primaryHex: String,
    val secondaryHex: String,
    val textHex: String,
    val mutedTextHex: String,
    val accentHex: String,
    val borderHex: String,
    val qrCardBgHex: String,
    val qrForegroundHex: String,
    val qrBackgroundHex: String,
    val isDarkSurface: Boolean
)

@Serializable
enum class PassColorTheme(
    val displayName: String,
    val palette: PassPaletteSpec
) {
    IVORY_GOLD(
        displayName = "Ivory & Gold",
        palette = PassPaletteSpec(
            backgroundHex = "#F8F6F1",
            surfaceHex = "#FFFFFF",
            primaryHex = "#1C2434",
            secondaryHex = "#8A6C35",
            textHex = "#171A21",
            mutedTextHex = "#525866",
            accentHex = "#B89B62",
            borderHex = "#D7CCB4",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#171A21",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = false
        )
    ),
    OFF_WHITE_FOREST(
        displayName = "Off-White & Forest Green",
        palette = PassPaletteSpec(
            backgroundHex = "#F5F8F5",
            surfaceHex = "#FFFFFF",
            primaryHex = "#1B4D3E",
            secondaryHex = "#2D6A4F",
            textHex = "#12221B",
            mutedTextHex = "#485E53",
            accentHex = "#C29B47",
            borderHex = "#BDD0C4",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#12221B",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = false
        )
    ),
    CREAM_CHAMPAGNE(
        displayName = "Cream & Champagne Gold",
        palette = PassPaletteSpec(
            backgroundHex = "#FAF4E8",
            surfaceHex = "#FFFDF9",
            primaryHex = "#4B3B21",
            secondaryHex = "#8F7034",
            textHex = "#241D14",
            mutedTextHex = "#635747",
            accentHex = "#C8A96A",
            borderHex = "#DFD0B1",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#241D14",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = false
        )
    ),
    BURGUNDY_GOLD(
        displayName = "Burgundy & Gold",
        palette = PassPaletteSpec(
            backgroundHex = "#581121",
            surfaceHex = "#6E1A2D",
            primaryHex = "#D8B66D",
            secondaryHex = "#F0D89B",
            textHex = "#FAF5EC",
            mutedTextHex = "#E5D3D0",
            accentHex = "#D8B66D",
            borderHex = "#995362",
            qrCardBgHex = "#FFFDF9",
            qrForegroundHex = "#3A0A15",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = true
        )
    ),
    MAROON_GOLD(
        displayName = "Maroon & Gold",
        palette = PassPaletteSpec(
            backgroundHex = "#480E17",
            surfaceHex = "#5B1520",
            primaryHex = "#DFBD74",
            secondaryHex = "#F2DC9F",
            textHex = "#FFFBF2",
            mutedTextHex = "#DFCDCB",
            accentHex = "#DFBD74",
            borderHex = "#8B4652",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#2E080E",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = true
        )
    ),
    WHITE_CHARCOAL(
        displayName = "White & Charcoal",
        palette = PassPaletteSpec(
            backgroundHex = "#FFFFFF",
            surfaceHex = "#F5F6F8",
            primaryHex = "#1E242D",
            secondaryHex = "#4C5563",
            textHex = "#111418",
            mutedTextHex = "#5A6270",
            accentHex = "#2B323D",
            borderHex = "#D4D8E0",
            qrCardBgHex = "#F5F6F8",
            qrForegroundHex = "#111418",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = false
        )
    ),
    NAVY_GOLD(
        displayName = "Navy & Gold",
        palette = PassPaletteSpec(
            backgroundHex = "#0F172A",
            surfaceHex = "#18233C",
            primaryHex = "#D8B979",
            secondaryHex = "#EBD4A2",
            textHex = "#F8F6F1",
            mutedTextHex = "#CBD5E1",
            accentHex = "#D8B979",
            borderHex = "#3A4B6C",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#0F172A",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = true
        )
    ),
    SAGE_IVORY(
        displayName = "Soft Sage Green & Ivory",
        palette = PassPaletteSpec(
            backgroundHex = "#ECF2EC",
            surfaceHex = "#FAFBF7",
            primaryHex = "#38573B",
            secondaryHex = "#557A58",
            textHex = "#1D2A1F",
            mutedTextHex = "#516453",
            accentHex = "#709172",
            borderHex = "#C2D2C1",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#233826",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = false
        )
    ),
    BLACK_GOLD(
        displayName = "Black & Gold",
        palette = PassPaletteSpec(
            backgroundHex = "#0B0B0D",
            surfaceHex = "#16161B",
            primaryHex = "#D4AF37",
            secondaryHex = "#EAD079",
            textHex = "#FAF7EF",
            mutedTextHex = "#C2BBB0",
            accentHex = "#D4AF37",
            borderHex = "#463B1E",
            qrCardBgHex = "#FFFFFF",
            qrForegroundHex = "#0B0B0D",
            qrBackgroundHex = "#FFFFFF",
            isDarkSurface = true
        )
    )
}

@Serializable
@Immutable
data class PassCustomColors(
    val backgroundHex: String? = null,
    val surfaceHex: String? = null,
    val primaryHex: String? = null,
    val secondaryHex: String? = null,
    val textHex: String? = null,
    val mutedTextHex: String? = null,
    val accentHex: String? = null,
    val borderHex: String? = null,
    val qrCardBgHex: String? = null,
    val qrForegroundHex: String? = null,
    val qrBackgroundHex: String? = null
)

@Serializable
enum class PassElementType(val displayName: String) {
    LOGO("Event Logo"),
    EVENT_TITLE("Event Title"),
    EVENT_SUBTITLE("Subtitle / Category"),
    ORGANIZER_INFO("Organizer Info"),
    ATTENDEE_NAME("Attendee Name"),
    ATTENDEE_META("Role / Organization"),
    REGISTRATION_FEE("Registration Fee"),
    PASS_CODE("Pass ID / Code"),
    SCHEDULE_VENUE("Date, Time & Venue"),
    QR_CODE("QR Code"),
    GUIDELINES_BLOCK("Event Guidelines")
}

@Serializable
enum class PassFontFamily(val displayName: String) {
    DISPLAY_SERIF("Editorial Serif"),
    EDITORIAL_SANS("Modern Sans"),
    TECH_MONO("Monospace"),
    SYSTEM_SANS("Clean System Sans"),
    SYSTEM_SERIF("Classic Serif")
}

@Serializable
enum class PassFontWeight(val displayName: String) {
    NORMAL("Regular"),
    MEDIUM("Medium"),
    SEMIBOLD("Semi-Bold"),
    BOLD("Bold")
}

@Serializable
enum class PassTextAlign(val displayName: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
enum class QrContentMode(val displayName: String) {
    ATTENDEE_TOKEN("Attendee Token (Check-In DB)"),
    PASS_ID("Pass Code / ID"),
    CUSTOM_URL("Custom Link / URL")
}

@Serializable
enum class QrFrameStyle(val displayName: String) {
    NONE("No Frame"),
    CLEAN_CARD("Clean Card"),
    BORDERED_FRAME("Bordered Frame"),
    ACCENT_BADGE("Accent Header Badge")
}

@Serializable
enum class GuidelineNumberingStyle(val displayName: String) {
    NUMERIC("1, 2, 3"),
    ZERO_PADDED("01, 02, 03"),
    BULLET("Bullets (•)"),
    NONE("No Numbers")
}

@Serializable
@Immutable
data class CustomGuidelineItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val showOnPass: Boolean = true
)

@Serializable
@Immutable
data class PassGuidelinesSpec(
    val items: List<CustomGuidelineItem> = defaultItems(),
    val showOnFront: Boolean = false,
    val showOnBack: Boolean = true,
    val separatePdfPage: Boolean = false,
    val numberingStyle: GuidelineNumberingStyle = GuidelineNumberingStyle.NUMERIC,
    val fontSizeSp: Float = 15f,
    val alignment: PassTextAlign = PassTextAlign.LEFT,
    val closingNote: String = ""
) {
    companion object {
        fun defaultItems(): List<CustomGuidelineItem> = listOf(
            CustomGuidelineItem(id = "g1", text = "Present this pass at check-in upon arrival."),
            CustomGuidelineItem(id = "g2", text = "Follow venue safety and organizer instructions."),
            CustomGuidelineItem(id = "g3", text = "This pass is personal and valid for this event only.")
        )
    }
}

@Serializable
@Immutable
data class PassElementSpec(
    val type: PassElementType,
    val visible: Boolean = true,
    val xRatio: Float,
    val yRatio: Float,
    val widthRatio: Float,
    val heightRatio: Float,
    val fontSizeSp: Float = 16f,
    val fontWeight: PassFontWeight = PassFontWeight.NORMAL,
    val fontFamily: PassFontFamily = PassFontFamily.EDITORIAL_SANS,
    val alignment: PassTextAlign = PassTextAlign.LEFT,
    val textColorHex: String? = null,
    val zIndex: Int = 1,
    val spacingDp: Float = 4f
)

@Serializable
@Immutable
data class PassDesignSpec(
    val templateId: PassTemplateId = PassTemplateId.PREMIUM_EVENT_TICKET,
    val orientation: PassOrientation = PassOrientation.HORIZONTAL,
    val sizePreset: PassSizePreset = PassSizePreset.TICKET_2_4,
    val theme: PassColorTheme = PassColorTheme.IVORY_GOLD,
    val customColors: PassCustomColors? = null,
    val qrEnabled: Boolean = true,
    val qrContentMode: QrContentMode = QrContentMode.ATTENDEE_TOKEN,
    val qrCustomBaseUrl: String = "",
    val qrFrameStyle: QrFrameStyle = QrFrameStyle.BORDERED_FRAME,
    val includeGatherDeskBranding: Boolean = false,
    val showPerforationLine: Boolean = true,
    val elements: List<PassElementSpec> = PassTemplateFactory.defaultElements(
        PassTemplateId.PREMIUM_EVENT_TICKET,
        PassOrientation.HORIZONTAL
    )
) {
    fun effectivePalette(): PassPaletteSpec {
        val base = theme.palette
        val ov = customColors ?: return base
        return base.copy(
            backgroundHex = ov.backgroundHex?.takeIf { it.isNotBlank() } ?: base.backgroundHex,
            surfaceHex = ov.surfaceHex?.takeIf { it.isNotBlank() } ?: base.surfaceHex,
            primaryHex = ov.primaryHex?.takeIf { it.isNotBlank() } ?: base.primaryHex,
            secondaryHex = ov.secondaryHex?.takeIf { it.isNotBlank() } ?: base.secondaryHex,
            textHex = ov.textHex?.takeIf { it.isNotBlank() } ?: base.textHex,
            mutedTextHex = ov.mutedTextHex?.takeIf { it.isNotBlank() } ?: base.mutedTextHex,
            accentHex = ov.accentHex?.takeIf { it.isNotBlank() } ?: base.accentHex,
            borderHex = ov.borderHex?.takeIf { it.isNotBlank() } ?: base.borderHex,
            qrCardBgHex = ov.qrCardBgHex?.takeIf { it.isNotBlank() } ?: base.qrCardBgHex,
            qrForegroundHex = ov.qrForegroundHex?.takeIf { it.isNotBlank() } ?: base.qrForegroundHex,
            qrBackgroundHex = ov.qrBackgroundHex?.takeIf { it.isNotBlank() } ?: base.qrBackgroundHex
        )
    }

    fun element(type: PassElementType): PassElementSpec? = elements.firstOrNull { it.type == type }

    fun updateElement(type: PassElementType, transform: (PassElementSpec) -> PassElementSpec): PassDesignSpec {
        val updated = elements.map { el ->
            if (el.type == type) PassTemplateFactory.clampElementBounds(transform(el)) else el
        }
        return copy(elements = updated)
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun toJson(spec: PassDesignSpec): String = json.encodeToString(spec)

        fun fromJson(raw: String?): PassDesignSpec? {
            if (raw.isNullOrBlank()) return null
            return runCatching { json.decodeFromString<PassDesignSpec>(raw) }.getOrNull()
        }
    }
}

object PassGuidelinesJson {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun toJson(spec: PassGuidelinesSpec): String = json.encodeToString(spec)

    fun fromJson(raw: String?): PassGuidelinesSpec {
        if (raw.isNullOrBlank()) return PassGuidelinesSpec()
        return runCatching { json.decodeFromString<PassGuidelinesSpec>(raw) }.getOrDefault(PassGuidelinesSpec())
    }
}

@Immutable
data class PassEditorHistory(
    val current: PassDesignSpec,
    val undoStack: List<PassDesignSpec> = emptyList(),
    val redoStack: List<PassDesignSpec> = emptyList()
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(next: PassDesignSpec): PassEditorHistory {
        if (next == current) return this
        return PassEditorHistory(
            current = next,
            undoStack = (undoStack + current).takeLast(30),
            redoStack = emptyList()
        )
    }

    fun undo(): PassEditorHistory {
        val prev = undoStack.lastOrNull() ?: return this
        return PassEditorHistory(
            current = prev,
            undoStack = undoStack.dropLast(1),
            redoStack = (redoStack + current).takeLast(30)
        )
    }

    fun redo(): PassEditorHistory {
        val next = redoStack.lastOrNull() ?: return this
        return PassEditorHistory(
            current = next,
            undoStack = (undoStack + current).takeLast(30),
            redoStack = redoStack.dropLast(1)
        )
    }
}

object PassTemplateFactory {
    fun clampElementBounds(el: PassElementSpec): PassElementSpec {
        val minW = if (el.type == PassElementType.QR_CODE || el.type == PassElementType.LOGO) 0.08f else 0.14f
        val minH = if (el.type == PassElementType.QR_CODE || el.type == PassElementType.LOGO) 0.08f else 0.045f
        val w = el.widthRatio.coerceIn(minW, 0.92f)
        val h = el.heightRatio.coerceIn(minH, 0.88f)
        val x = el.xRatio.coerceIn(0.03f, (0.97f - w).coerceAtLeast(0.03f))
        val y = el.yRatio.coerceIn(0.03f, (0.97f - h).coerceAtLeast(0.03f))
        return el.copy(
            xRatio = x,
            yRatio = y,
            widthRatio = w,
            heightRatio = h,
            fontSizeSp = el.fontSizeSp.coerceIn(9f, 52f),
            spacingDp = el.spacingDp.coerceIn(0f, 24f),
            zIndex = el.zIndex.coerceIn(0, 20)
        )
    }

    fun createDefaultSpec(
        templateId: PassTemplateId,
        orientation: PassOrientation = templateId.defaultOrientation,
        theme: PassColorTheme = PassColorTheme.IVORY_GOLD,
        sizePreset: PassSizePreset = when {
            orientation == templateId.defaultOrientation -> templateId.defaultSize
            orientation == PassOrientation.VERTICAL -> PassSizePreset.PORTRAIT_2_3
            else -> PassSizePreset.BADGE_1_6
        },
        qrEnabled: Boolean = true,
        includeGatherDeskBranding: Boolean = false
    ): PassDesignSpec {
        return PassDesignSpec(
            templateId = templateId,
            orientation = orientation,
            sizePreset = sizePreset,
            theme = theme,
            qrEnabled = qrEnabled,
            includeGatherDeskBranding = includeGatherDeskBranding,
            showPerforationLine = templateId == PassTemplateId.PREMIUM_EVENT_TICKET,
            elements = defaultElements(templateId, orientation)
        )
    }

    fun defaultElements(
        templateId: PassTemplateId,
        orientation: PassOrientation
    ): List<PassElementSpec> {
        val raw = if (orientation == PassOrientation.HORIZONTAL) {
            horizontalTemplateElements(templateId)
        } else {
            verticalTemplateElements(templateId)
        }
        return raw.map(::clampElementBounds)
    }

    private fun horizontalTemplateElements(templateId: PassTemplateId): List<PassElementSpec> {
        return when (templateId) {
            PassTemplateId.PREMIUM_EVENT_TICKET -> listOf(
                el(PassElementType.LOGO, 0.04f, 0.08f, 0.085f, 0.19f, zIndex = 3),
                el(PassElementType.EVENT_TITLE, 0.14f, 0.08f, 0.54f, 0.11f, 30f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, zIndex = 3),
                el(PassElementType.EVENT_SUBTITLE, 0.14f, 0.20f, 0.54f, 0.065f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.ORGANIZER_INFO, 0.14f, 0.27f, 0.54f, 0.055f, 13f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.055f, 0.42f, 0.42f, 0.14f, 28f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.055f, 0.57f, 0.42f, 0.12f, 15f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.49f, 0.44f, 0.18f, 0.08f, 16f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.49f, 0.55f, 0.18f, 0.12f, 15f, PassFontWeight.SEMIBOLD, PassFontFamily.TECH_MONO, zIndex = 4),
                el(PassElementType.SCHEDULE_VENUE, 0.045f, 0.77f, 0.64f, 0.16f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.QR_CODE, 0.755f, 0.16f, 0.205f, 0.52f, 13f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.05f, 0.74f, 0.63f, 0.19f, 11f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, visible = true, zIndex = 2)
            )
            PassTemplateId.LUXURY_HORIZONTAL -> listOf(
                el(PassElementType.LOGO, 0.44f, 0.07f, 0.12f, 0.14f, alignment = PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.EVENT_TITLE, 0.08f, 0.22f, 0.60f, 0.12f, 29f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.EVENT_SUBTITLE, 0.08f, 0.35f, 0.60f, 0.06f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.ORGANIZER_INFO, 0.08f, 0.42f, 0.60f, 0.055f, 13f, PassFontWeight.NORMAL, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.08f, 0.51f, 0.58f, 0.12f, 27f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.08f, 0.64f, 0.37f, 0.10f, 14f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.47f, 0.64f, 0.20f, 0.065f, 14f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.47f, 0.71f, 0.20f, 0.065f, 14f, PassFontWeight.SEMIBOLD, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.SCHEDULE_VENUE, 0.08f, 0.79f, 0.60f, 0.14f, 13.5f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.QR_CODE, 0.72f, 0.22f, 0.22f, 0.56f, 12f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.08f, 0.80f, 0.60f, 0.14f, 11f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 2)
            )
            PassTemplateId.MINIMAL_HORIZONTAL -> listOf(
                el(PassElementType.LOGO, 0.05f, 0.08f, 0.09f, 0.14f, zIndex = 3),
                el(PassElementType.EVENT_TITLE, 0.16f, 0.08f, 0.52f, 0.11f, 27f, PassFontWeight.BOLD, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.EVENT_SUBTITLE, 0.16f, 0.20f, 0.52f, 0.06f, 13f, PassFontWeight.MEDIUM, PassFontFamily.TECH_MONO, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.05f, 0.34f, 0.61f, 0.14f, 30f, PassFontWeight.BOLD, PassFontFamily.EDITORIAL_SANS, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.05f, 0.49f, 0.39f, 0.11f, 15f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.46f, 0.49f, 0.21f, 0.07f, 15f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.46f, 0.57f, 0.21f, 0.07f, 14f, PassFontWeight.MEDIUM, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.ORGANIZER_INFO, 0.05f, 0.66f, 0.61f, 0.06f, 13f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.SCHEDULE_VENUE, 0.05f, 0.75f, 0.62f, 0.17f, 13.5f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.QR_CODE, 0.72f, 0.18f, 0.23f, 0.62f, 12f, PassFontWeight.MEDIUM, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.05f, 0.76f, 0.62f, 0.16f, 11f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 2)
            )
            else -> listOf( // CLASSIC_HORIZONTAL, CLASSIC_VERTICAL(horiz), LUXURY_VERTICAL(horiz), MODERN_VERTICAL(horiz)
                el(PassElementType.LOGO, 0.05f, 0.08f, 0.10f, 0.17f, zIndex = 3),
                el(PassElementType.EVENT_TITLE, 0.17f, 0.08f, 0.50f, 0.11f, 28f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, zIndex = 3),
                el(PassElementType.EVENT_SUBTITLE, 0.17f, 0.20f, 0.50f, 0.06f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.ORGANIZER_INFO, 0.17f, 0.27f, 0.50f, 0.055f, 13f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.05f, 0.40f, 0.41f, 0.14f, 26f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.05f, 0.55f, 0.41f, 0.12f, 15f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.48f, 0.42f, 0.19f, 0.08f, 15f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.48f, 0.52f, 0.19f, 0.11f, 14.5f, PassFontWeight.SEMIBOLD, PassFontFamily.TECH_MONO, zIndex = 4),
                el(PassElementType.SCHEDULE_VENUE, 0.05f, 0.74f, 0.62f, 0.18f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, zIndex = 3),
                el(PassElementType.QR_CODE, 0.71f, 0.18f, 0.24f, 0.62f, 12f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.05f, 0.76f, 0.62f, 0.16f, 11f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, zIndex = 2)
            )
        }
    }

    private fun verticalTemplateElements(templateId: PassTemplateId): List<PassElementSpec> {
        return when (templateId) {
            PassTemplateId.LUXURY_VERTICAL -> listOf(
                el(PassElementType.LOGO, 0.36f, 0.05f, 0.28f, 0.10f, alignment = PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.EVENT_TITLE, 0.08f, 0.16f, 0.84f, 0.085f, 28f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.EVENT_SUBTITLE, 0.08f, 0.25f, 0.84f, 0.045f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.ORGANIZER_INFO, 0.08f, 0.30f, 0.84f, 0.045f, 13f, PassFontWeight.NORMAL, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.08f, 0.38f, 0.84f, 0.095f, 28f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.08f, 0.48f, 0.84f, 0.065f, 15f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.08f, 0.56f, 0.40f, 0.055f, 15f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.52f, 0.56f, 0.40f, 0.055f, 15f, PassFontWeight.SEMIBOLD, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.SCHEDULE_VENUE, 0.08f, 0.63f, 0.84f, 0.10f, 13.5f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.QR_CODE, 0.30f, 0.75f, 0.40f, 0.20f, 12f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.08f, 0.75f, 0.84f, 0.19f, 11.5f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 2)
            )
            PassTemplateId.MODERN_VERTICAL -> listOf(
                el(PassElementType.LOGO, 0.07f, 0.055f, 0.18f, 0.10f, zIndex = 4),
                el(PassElementType.EVENT_TITLE, 0.27f, 0.055f, 0.66f, 0.08f, 27f, PassFontWeight.BOLD, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.EVENT_SUBTITLE, 0.27f, 0.14f, 0.66f, 0.045f, 14f, PassFontWeight.MEDIUM, PassFontFamily.TECH_MONO, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.ORGANIZER_INFO, 0.07f, 0.21f, 0.86f, 0.045f, 13f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.07f, 0.29f, 0.86f, 0.10f, 30f, PassFontWeight.BOLD, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.07f, 0.40f, 0.86f, 0.07f, 15.5f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.07f, 0.49f, 0.42f, 0.055f, 16f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.51f, 0.49f, 0.42f, 0.055f, 15.5f, PassFontWeight.SEMIBOLD, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.SCHEDULE_VENUE, 0.07f, 0.57f, 0.86f, 0.11f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 3),
                el(PassElementType.QR_CODE, 0.29f, 0.71f, 0.42f, 0.23f, 12f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.07f, 0.71f, 0.86f, 0.22f, 11.5f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.LEFT, zIndex = 2)
            )
            else -> listOf( // CLASSIC_VERTICAL & any other template rendered vertically
                el(PassElementType.LOGO, 0.37f, 0.05f, 0.26f, 0.10f, alignment = PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.EVENT_TITLE, 0.07f, 0.165f, 0.86f, 0.08f, 27f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.EVENT_SUBTITLE, 0.07f, 0.25f, 0.86f, 0.045f, 14f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.ORGANIZER_INFO, 0.07f, 0.30f, 0.86f, 0.045f, 13f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.ATTENDEE_NAME, 0.07f, 0.38f, 0.86f, 0.095f, 27f, PassFontWeight.BOLD, PassFontFamily.DISPLAY_SERIF, PassTextAlign.CENTER, zIndex = 4),
                el(PassElementType.ATTENDEE_META, 0.07f, 0.485f, 0.86f, 0.065f, 15f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 4),
                el(PassElementType.PASS_CODE, 0.07f, 0.57f, 0.42f, 0.055f, 15f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.LEFT, zIndex = 4),
                el(PassElementType.REGISTRATION_FEE, 0.51f, 0.57f, 0.42f, 0.055f, 15f, PassFontWeight.SEMIBOLD, PassFontFamily.TECH_MONO, PassTextAlign.RIGHT, zIndex = 4),
                el(PassElementType.SCHEDULE_VENUE, 0.07f, 0.64f, 0.86f, 0.10f, 13.5f, PassFontWeight.MEDIUM, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 3),
                el(PassElementType.QR_CODE, 0.31f, 0.76f, 0.38f, 0.195f, 12f, PassFontWeight.BOLD, PassFontFamily.TECH_MONO, PassTextAlign.CENTER, zIndex = 5),
                el(PassElementType.GUIDELINES_BLOCK, 0.07f, 0.76f, 0.86f, 0.18f, 11.5f, PassFontWeight.NORMAL, PassFontFamily.EDITORIAL_SANS, PassTextAlign.CENTER, zIndex = 2)
            )
        }
    }

    private fun el(
        type: PassElementType,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        fontSizeSp: Float = 15f,
        weight: PassFontWeight = PassFontWeight.NORMAL,
        family: PassFontFamily = PassFontFamily.EDITORIAL_SANS,
        alignment: PassTextAlign = PassTextAlign.LEFT,
        visible: Boolean = true,
        zIndex: Int = 1
    ) = PassElementSpec(
        type = type,
        visible = visible,
        xRatio = x,
        yRatio = y,
        widthRatio = w,
        heightRatio = h,
        fontSizeSp = fontSizeSp,
        fontWeight = weight,
        fontFamily = family,
        alignment = alignment,
        zIndex = zIndex
    )
}
