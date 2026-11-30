package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pass.PassColorTheme
import com.example.pass.PassCustomColors
import com.example.pass.PassDesignSpec
import com.example.pass.PassElementType
import com.example.pass.PassFontFamily
import com.example.pass.PassFontWeight
import com.example.pass.PassOrientation
import com.example.pass.PassSizePreset
import com.example.pass.PassTemplateFactory
import com.example.pass.PassTemplateId
import com.example.pass.PassTextAlign
import com.example.pass.QrContentMode
import com.example.pass.QrFrameStyle
import com.example.ui.theme.LuxuryChampagne
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryStoneSurface
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import kotlin.math.roundToInt

private fun parseComposeColor(hex: String, fallback: Color = LuxuryMidnightNavy): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }.getOrDefault(fallback)
}

@Composable
fun PassInteractivePreviewCanvas(
    bitmap: Bitmap?,
    spec: PassDesignSpec,
    isFrontSide: Boolean,
    dragEditEnabled: Boolean,
    selectedElement: PassElementType?,
    onSelectElement: (PassElementType?) -> Unit,
    onUpdatePassDesign: (PassDesignSpec, Boolean, Boolean) -> Unit,
    onCommitPassDesign: () -> Unit,
    onInspectZoom: () -> Unit
) {
    val (logicalW, logicalH) = spec.sizePreset.logicalSize(spec.orientation)
    val aspect = (logicalW / logicalH).coerceIn(0.45f, 3.0f)
    val palette = spec.effectivePalette()
    val borderColor = parseComposeColor(palette.accentHex, LuxuryChampagne)
    val bgFallback = parseComposeColor(palette.backgroundHex, LuxuryMidnightNavy)

    val latestSpec by rememberUpdatedState(spec)
    val latestSelected by rememberUpdatedState(selectedElement)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (spec.orientation == PassOrientation.VERTICAL) Modifier.padding(horizontal = 42.dp)
                else Modifier
            )
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(10.dp))
            .background(bgFallback)
            .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .testTag("pass_landscape_preview_card"),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = if (isFrontSide) "Event Pass Front Preview" else "Event Guidelines Side Preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.High
            )
        } else {
            Text(
                text = "Rendering pass preview…",
                style = MaterialTheme.typography.labelMedium,
                color = if (palette.isDarkSurface) LuxuryOnNavyIvory else LuxuryCharcoalInk
            )
        }

        if (isFrontSide && dragEditEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dragEditEnabled) {
                        detectTapGestures { tapOffset ->
                            val wPx = size.width.toFloat().coerceAtLeast(1f)
                            val hPx = size.height.toFloat().coerceAtLeast(1f)
                            val rx = tapOffset.x / wPx
                            val ry = tapOffset.y / hPx
                            val hit = latestSpec.elements
                                .filter { it.visible && (it.type != PassElementType.QR_CODE || latestSpec.qrEnabled) }
                                .sortedByDescending { it.zIndex }
                                .firstOrNull { el ->
                                    rx in el.xRatio..(el.xRatio + el.widthRatio) &&
                                        ry in el.yRatio..(el.yRatio + el.heightRatio)
                                }
                            onSelectElement(hit?.type)
                        }
                    }
                    .pointerInput(dragEditEnabled) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val wPx = size.width.toFloat().coerceAtLeast(1f)
                                val hPx = size.height.toFloat().coerceAtLeast(1f)
                                val rx = startOffset.x / wPx
                                val ry = startOffset.y / hPx
                                val curSel = latestSelected
                                val hitCurrent = curSel?.let { latestSpec.element(it) }?.let { el ->
                                    rx in el.xRatio..(el.xRatio + el.widthRatio) &&
                                        ry in el.yRatio..(el.yRatio + el.heightRatio)
                                } ?: false
                                if (!hitCurrent) {
                                    val hit = latestSpec.elements
                                        .filter { it.visible && (it.type != PassElementType.QR_CODE || latestSpec.qrEnabled) }
                                        .sortedByDescending { it.zIndex }
                                        .firstOrNull { el ->
                                            rx in el.xRatio..(el.xRatio + el.widthRatio) &&
                                                ry in el.yRatio..(el.yRatio + el.heightRatio)
                                        }
                                    if (hit != null) onSelectElement(hit.type)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val targetType = latestSelected ?: return@detectDragGestures
                                val wPx = size.width.toFloat().coerceAtLeast(1f)
                                val hPx = size.height.toFloat().coerceAtLeast(1f)
                                val dxRatio = dragAmount.x / wPx
                                val dyRatio = dragAmount.y / hPx
                                val updated = latestSpec.updateElement(targetType) { el ->
                                    el.copy(
                                        xRatio = el.xRatio + dxRatio,
                                        yRatio = el.yRatio + dyRatio
                                    )
                                }
                                onUpdatePassDesign(updated, false, false)
                            },
                            onDragEnd = {
                                onUpdatePassDesign(latestSpec, true, true)
                                onCommitPassDesign()
                            }
                        )
                    }
            ) {
                val selSpec = selectedElement?.let { spec.element(it) }
                if (selSpec != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val left = selSpec.xRatio * size.width
                        val top = selSpec.yRatio * size.height
                        val boxW = selSpec.widthRatio * size.width
                        val boxH = selSpec.heightRatio * size.height
                        drawRect(
                            color = LuxuryChampagne,
                            topLeft = Offset(left, top),
                            size = Size(boxW, boxH),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                            )
                        )
                        val handleR = 4.5.dp.toPx()
                        listOf(
                            Offset(left, top),
                            Offset(left + boxW, top),
                            Offset(left, top + boxH),
                            Offset(left + boxW, top + boxH)
                        ).forEach { pt ->
                            drawCircle(color = LuxuryMidnightNavy, radius = handleR, center = pt)
                            drawCircle(color = LuxuryChampagne, radius = handleR - 1.2.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onInspectZoom() }
            )
        }
    }
}

@Composable
fun PassTemplateAndThemeControls(
    spec: PassDesignSpec,
    onUpdatePassDesign: (PassDesignSpec, Boolean, Boolean) -> Unit
) {
    var showCustomColors by remember { mutableStateOf(spec.customColors != null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("PASS TEMPLATE (7 LAYOUTS)", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PassTemplateId.entries.forEach { tpl ->
                val sel = spec.templateId == tpl
                FilterChip(
                    selected = sel,
                    onClick = {
                        val nextOri = tpl.defaultOrientation
                        val nextSpec = PassTemplateFactory.createDefaultSpec(
                            templateId = tpl,
                            orientation = nextOri,
                            theme = spec.theme,
                            sizePreset = tpl.defaultSize,
                            qrEnabled = spec.qrEnabled,
                            includeGatherDeskBranding = spec.includeGatherDeskBranding
                        ).copy(
                            customColors = spec.customColors,
                            qrContentMode = spec.qrContentMode,
                            qrCustomBaseUrl = spec.qrCustomBaseUrl,
                            qrFrameStyle = spec.qrFrameStyle
                        )
                        onUpdatePassDesign(nextSpec, true, true)
                    },
                    label = { Text(tpl.displayName) },
                    colors = sovereignChipColors(),
                    border = sovereignChipBorder(sel),
                    modifier = Modifier.testTag("pass_tpl_${tpl.name.lowercase()}")
                )
            }
        }
        Text(spec.templateId.summary, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)

        HorizontalDivider(color = LuxuryHairline)
        Text("ORIENTATION & PROPORTION", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PassOrientation.entries.forEach { ori ->
                val sel = spec.orientation == ori
                FilterChip(
                    selected = sel,
                    onClick = {
                        if (!sel) {
                            val nextSize = when {
                                ori == PassOrientation.VERTICAL && spec.sizePreset == PassSizePreset.TICKET_2_4 ->
                                    PassSizePreset.PORTRAIT_2_3
                                ori == PassOrientation.HORIZONTAL && spec.sizePreset == PassSizePreset.PORTRAIT_2_3 ->
                                    PassSizePreset.BADGE_1_6
                                else -> spec.sizePreset
                            }
                            val nextSpec = spec.copy(
                                orientation = ori,
                                sizePreset = nextSize,
                                elements = PassTemplateFactory.defaultElements(spec.templateId, ori)
                            )
                            onUpdatePassDesign(nextSpec, true, true)
                        }
                    },
                    label = { Text(ori.displayName) },
                    colors = sovereignChipColors(),
                    border = sovereignChipBorder(sel),
                    modifier = Modifier.testTag("pass_ori_${ori.name.lowercase()}")
                )
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PassSizePreset.entries.forEach { preset ->
                val sel = spec.sizePreset == preset
                FilterChip(
                    selected = sel,
                    onClick = { onUpdatePassDesign(spec.copy(sizePreset = preset), true, true) },
                    label = { Text(preset.displayName) },
                    colors = sovereignChipColors(),
                    border = sovereignChipBorder(sel),
                    modifier = Modifier.testTag("pass_size_${preset.name.lowercase()}")
                )
            }
        }

        if (spec.templateId == PassTemplateId.PREMIUM_EVENT_TICKET) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Stub Perforation Line", style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                Switch(
                    checked = spec.showPerforationLine,
                    onCheckedChange = { onUpdatePassDesign(spec.copy(showPerforationLine = it), true, true) },
                    colors = SwitchDefaults.colors(checkedTrackColor = LuxuryMidnightNavy)
                )
            }
        }

        HorizontalDivider(color = LuxuryHairline)
        Text("COLOR THEME (9 CURATED PALETTES)", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PassColorTheme.entries.forEach { theme ->
                val sel = spec.theme == theme
                val bgCol = parseComposeColor(theme.palette.backgroundHex, LuxuryPorcelain)
                val accCol = parseComposeColor(theme.palette.accentHex, LuxuryGoldInk)
                SovereignCard(
                    onClick = { onUpdatePassDesign(spec.copy(theme = theme), true, true) },
                    borderColor = if (sel) LuxuryMidnightNavy else LuxuryHairline,
                    containerColor = if (sel) LuxuryStoneSurface else LuxuryPorcelain,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier
                        .width(156.dp)
                        .testTag("pass_theme_${theme.name.lowercase()}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(bgCol)
                                .border(2.dp, accCol, CircleShape)
                        )
                        Text(
                            text = theme.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = LuxuryCharcoalInk,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Custom Color Overrides", style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                Text("Override background, accent, text, or border hex codes", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
            }
            Switch(
                checked = showCustomColors,
                onCheckedChange = { enabled ->
                    showCustomColors = enabled
                    if (!enabled) {
                        onUpdatePassDesign(spec.copy(customColors = null), true, true)
                    } else if (spec.customColors == null) {
                        onUpdatePassDesign(spec.copy(customColors = PassCustomColors()), true, true)
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = LuxuryMidnightNavy)
            )
        }

        if (showCustomColors) {
            val ov = spec.customColors ?: PassCustomColors()
            var bgHex by remember(ov.backgroundHex) { mutableStateOf(ov.backgroundHex.orEmpty()) }
            var accentHex by remember(ov.accentHex) { mutableStateOf(ov.accentHex.orEmpty()) }
            var primaryHex by remember(ov.primaryHex) { mutableStateOf(ov.primaryHex.orEmpty()) }
            var textHex by remember(ov.textHex) { mutableStateOf(ov.textHex.orEmpty()) }
            var borderHex by remember(ov.borderHex) { mutableStateOf(ov.borderHex.orEmpty()) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SovereignTextField(
                    value = bgHex,
                    onValueChange = {
                        bgHex = it
                        onUpdatePassDesign(spec.copy(customColors = ov.copy(backgroundHex = it.ifBlank { null })), false, false)
                    },
                    label = "Background Hex",
                    placeholder = spec.theme.palette.backgroundHex,
                    modifier = Modifier.weight(1f)
                )
                SovereignTextField(
                    value = accentHex,
                    onValueChange = {
                        accentHex = it
                        onUpdatePassDesign(spec.copy(customColors = ov.copy(accentHex = it.ifBlank { null })), false, false)
                    },
                    label = "Accent Hex",
                    placeholder = spec.theme.palette.accentHex,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SovereignTextField(
                    value = primaryHex,
                    onValueChange = {
                        primaryHex = it
                        onUpdatePassDesign(spec.copy(customColors = ov.copy(primaryHex = it.ifBlank { null })), false, false)
                    },
                    label = "Primary Hex",
                    placeholder = spec.theme.palette.primaryHex,
                    modifier = Modifier.weight(1f)
                )
                SovereignTextField(
                    value = textHex,
                    onValueChange = {
                        textHex = it
                        onUpdatePassDesign(spec.copy(customColors = ov.copy(textHex = it.ifBlank { null })), false, false)
                    },
                    label = "Text Hex",
                    placeholder = spec.theme.palette.textHex,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SovereignTextField(
                    value = borderHex,
                    onValueChange = {
                        borderHex = it
                        onUpdatePassDesign(spec.copy(customColors = ov.copy(borderHex = it.ifBlank { null })), false, false)
                    },
                    label = "Border Hex",
                    placeholder = spec.theme.palette.borderHex,
                    modifier = Modifier.weight(1f)
                )
                SovereignSecondaryButton(
                    text = "Apply Colors",
                    onClick = { onUpdatePassDesign(spec, true, true) }
                )
            }
        }
    }
}

@Composable
fun PassElementInspectorPanel(
    spec: PassDesignSpec,
    selectedElement: PassElementType?,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectElement: (PassElementType?) -> Unit,
    onUpdatePassDesign: (PassDesignSpec, Boolean, Boolean) -> Unit,
    onCommitPassDesign: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetLayout: () -> Unit
) {
    val activeType = selectedElement ?: PassElementType.EVENT_TITLE
    val elSpec = spec.element(activeType)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SovereignSecondaryButton(
                text = "Undo",
                icon = Icons.AutoMirrored.Filled.Undo,
                enabled = canUndo,
                onClick = onUndo,
                modifier = Modifier.testTag("pass_undo_btn")
            )
            SovereignSecondaryButton(
                text = "Redo",
                icon = Icons.AutoMirrored.Filled.Redo,
                enabled = canRedo,
                onClick = onRedo,
                modifier = Modifier.testTag("pass_redo_btn")
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onResetLayout, modifier = Modifier.testTag("pass_reset_layout_btn")) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, tint = LuxuryMidnightNavy, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset Layout", color = LuxuryMidnightNavy)
            }
        }

        Text("SELECT ELEMENT TO EDIT OR DRAG ON CANVAS", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PassElementType.entries.forEach { type ->
                val sel = activeType == type
                val visible = spec.element(type)?.visible ?: true
                FilterChip(
                    selected = sel,
                    onClick = { onSelectElement(type) },
                    label = { Text(if (visible) type.displayName else "${type.displayName} (Hidden)") },
                    colors = sovereignChipColors(),
                    border = sovereignChipBorder(sel),
                    modifier = Modifier.testTag("pass_el_${type.name.lowercase()}")
                )
            }
        }

        if (elSpec != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Visible on Pass Front", style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                Switch(
                    checked = elSpec.visible,
                    onCheckedChange = { vis ->
                        onUpdatePassDesign(spec.updateElement(activeType) { it.copy(visible = vis) }, true, true)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = LuxuryMidnightNavy)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("X: ${(elSpec.xRatio * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = LuxurySecondaryInk)
                    Slider(
                        value = elSpec.xRatio,
                        onValueChange = { v -> onUpdatePassDesign(spec.updateElement(activeType) { it.copy(xRatio = v) }, false, false) },
                        onValueChangeFinished = { onUpdatePassDesign(spec, true, true); onCommitPassDesign() },
                        valueRange = 0.03f..0.90f
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Y: ${(elSpec.yRatio * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = LuxurySecondaryInk)
                    Slider(
                        value = elSpec.yRatio,
                        onValueChange = { v -> onUpdatePassDesign(spec.updateElement(activeType) { it.copy(yRatio = v) }, false, false) },
                        onValueChangeFinished = { onUpdatePassDesign(spec, true, true); onCommitPassDesign() },
                        valueRange = 0.03f..0.90f
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Width: ${(elSpec.widthRatio * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = LuxurySecondaryInk)
                    Slider(
                        value = elSpec.widthRatio,
                        onValueChange = { v -> onUpdatePassDesign(spec.updateElement(activeType) { it.copy(widthRatio = v) }, false, false) },
                        onValueChangeFinished = { onUpdatePassDesign(spec, true, true); onCommitPassDesign() },
                        valueRange = 0.08f..0.92f
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Height: ${(elSpec.heightRatio * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = LuxurySecondaryInk)
                    Slider(
                        value = elSpec.heightRatio,
                        onValueChange = { v -> onUpdatePassDesign(spec.updateElement(activeType) { it.copy(heightRatio = v) }, false, false) },
                        onValueChangeFinished = { onUpdatePassDesign(spec, true, true); onCommitPassDesign() },
                        valueRange = 0.045f..0.88f
                    )
                }
            }

            if (activeType != PassElementType.LOGO && activeType != PassElementType.QR_CODE) {
                Text("Font Family & Weight", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PassFontFamily.entries.forEach { fam ->
                        val sel = elSpec.fontFamily == fam
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdatePassDesign(spec.updateElement(activeType) { it.copy(fontFamily = fam) }, true, true) },
                            label = { Text(fam.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PassFontWeight.entries.forEach { wt ->
                        val sel = elSpec.fontWeight == wt
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdatePassDesign(spec.updateElement(activeType) { it.copy(fontWeight = wt) }, true, true) },
                            label = { Text(wt.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                    PassTextAlign.entries.forEach { al ->
                        val sel = elSpec.alignment == al
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdatePassDesign(spec.updateElement(activeType) { it.copy(alignment = al) }, true, true) },
                            label = { Text(al.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }

                Text("Font Size: ${elSpec.fontSizeSp.roundToInt()} sp · Line Spacing: ${elSpec.spacingDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall, color = LuxurySecondaryInk)
                Slider(
                    value = elSpec.fontSizeSp,
                    onValueChange = { v -> onUpdatePassDesign(spec.updateElement(activeType) { it.copy(fontSizeSp = v) }, false, false) },
                    onValueChangeFinished = { onUpdatePassDesign(spec, true, true); onCommitPassDesign() },
                    valueRange = 9f..48f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var colorHex by remember(activeType, elSpec.textColorHex) { mutableStateOf(elSpec.textColorHex.orEmpty()) }
                SovereignTextField(
                    value = colorHex,
                    onValueChange = { colorHex = it },
                    label = "Element Color Hex (optional)",
                    placeholder = spec.effectivePalette().textHex,
                    modifier = Modifier.weight(1f)
                )
                SovereignSecondaryButton(
                    text = "Set",
                    onClick = {
                        onUpdatePassDesign(
                            spec.updateElement(activeType) { it.copy(textColorHex = colorHex.trim().ifBlank { null }) },
                            true,
                            true
                        )
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SovereignSecondaryButton(
                    text = "Send Back (${elSpec.zIndex})",
                    icon = Icons.Default.ArrowDownward,
                    onClick = { onUpdatePassDesign(spec.updateElement(activeType) { it.copy(zIndex = it.zIndex - 1) }, true, true) },
                    modifier = Modifier.weight(1f)
                )
                SovereignSecondaryButton(
                    text = "Bring Forward",
                    icon = Icons.Default.ArrowUpward,
                    onClick = { onUpdatePassDesign(spec.updateElement(activeType) { it.copy(zIndex = it.zIndex + 1) }, true, true) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun PassQrAndBrandingControls(
    spec: PassDesignSpec,
    hasCustomLogo: Boolean,
    onUpdatePassDesign: (PassDesignSpec, Boolean, Boolean) -> Unit,
    onOpenEventSetup: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Include QR Code on Pass", style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk)
                Text("Turn off to remove QR and expand attendee & venue details.", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
            }
            Switch(
                checked = spec.qrEnabled,
                onCheckedChange = { enabled ->
                    onUpdatePassDesign(spec.copy(qrEnabled = enabled), true, true)
                },
                colors = SwitchDefaults.colors(checkedTrackColor = LuxuryMidnightNavy),
                modifier = Modifier.testTag("pass_qr_enabled_switch")
            )
        }

        if (spec.qrEnabled) {
            Text("QR CONTENT MODE", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QrContentMode.entries.forEach { mode ->
                    val sel = spec.qrContentMode == mode
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdatePassDesign(spec.copy(qrContentMode = mode), true, true) },
                        label = { Text(mode.displayName) },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(sel)
                    )
                }
            }
            if (spec.qrContentMode == QrContentMode.CUSTOM_URL) {
                var urlInput by remember(spec.qrCustomBaseUrl) { mutableStateOf(spec.qrCustomBaseUrl) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SovereignTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = "Custom Check-in / Event URL",
                        placeholder = "https://yourevent.org/verify",
                        modifier = Modifier.weight(1f)
                    )
                    SovereignSecondaryButton(
                        text = "Save",
                        onClick = { onUpdatePassDesign(spec.copy(qrCustomBaseUrl = urlInput.trim()), true, true) }
                    )
                }
            }

            Text("QR CONTAINER STYLE", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QrFrameStyle.entries.forEach { style ->
                    val sel = spec.qrFrameStyle == style
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdatePassDesign(spec.copy(qrFrameStyle = style), true, true) },
                        label = { Text(style.displayName) },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(sel)
                    )
                }
            }
        }

        HorizontalDivider(color = LuxuryHairline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("GatherDesk Watermark on Pass", style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                Text("Off by default for pure custom branding.", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
            }
            Switch(
                checked = spec.includeGatherDeskBranding,
                onCheckedChange = { enabled ->
                    onUpdatePassDesign(spec.copy(includeGatherDeskBranding = enabled), true, true)
                },
                colors = SwitchDefaults.colors(checkedTrackColor = LuxuryMidnightNavy)
            )
        }

        SovereignSecondaryButton(
            text = if (hasCustomLogo) "Change Event Logo & Guidelines" else "Upload Custom Logo & Edit Guidelines",
            icon = Icons.Default.Tune,
            onClick = onOpenEventSetup,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
