package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.DefaultEventConstants
import com.example.data.local.PassEntity
import com.example.data.local.StudentEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.CheckInMethod
import com.example.data.model.Gender
import com.example.data.model.PassStatus
import com.example.data.model.PassVariant
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import com.example.pass.PassDesignSpec
import com.example.pass.PassElementType
import com.example.service.PassPdfAndImageExporter
import com.example.ui.theme.EmptyStatePanel
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySegmentedTabs
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.MetricTile
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class PassSidePreview(val label: String) {
    PASS("Pass Front"),
    GUIDELINES("Guidelines Side")
}

private val STUDIO_TABS = listOf("Layout & Theme", "Customize Elements", "QR & Brand")

@Composable
fun PassStudioScreen(
    state: GatherDeskUiState,
    onGeneratePass: (studentId: String, variant: PassVariant?, regenerate: Boolean) -> Unit,
    onBulkGenerateUnissued: (List<String>) -> Unit,
    onRevokePass: (passId: String, reason: String) -> Unit,
    onExportSharePng: (StudentEntity, PassEntity, Boolean, (Intent) -> Unit) -> Unit,
    onExportSharePdf: (List<Pair<StudentEntity, PassEntity>>, String, (Intent) -> Unit) -> Unit,
    onPrintPasses: (List<Pair<StudentEntity, PassEntity>>, String) -> Unit = { _, _ -> },
    onUpdatePassDesign: (PassDesignSpec, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onCommitPassDesign: () -> Unit = {},
    onUndoPassEdit: () -> Unit = {},
    onRedoPassEdit: () -> Unit = {},
    onResetPassLayout: () -> Unit = {},
    onSelectEditorElement: (PassElementType?) -> Unit = {},
    onOpenEventSetup: () -> Unit = {}
) {
    val context = LocalContext.current
    val spec = state.passDesignSpec
    val guidelines = state.guidelinesSpec
    val cfg = state.eventConfig

    var previewVariant by remember { mutableStateOf(PassVariant.STANDARD) }
    var previewSide by remember { mutableStateOf(PassSidePreview.PASS) }
    var dragEditEnabled by remember { mutableStateOf(false) }
    var studioTabIndex by remember { mutableIntStateOf(0) }
    var selectedPreviewPassId by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf<PassStatus?>(PassStatus.ACTIVE) }
    var searchQuery by remember { mutableStateOf("") }
    var revokingPass by remember { mutableStateOf<PassEntity?>(null) }
    var revokeReason by remember { mutableStateOf("") }
    var showZoomedPreview by remember { mutableStateOf(false) }

    val studentMap = remember(state.students) { state.students.associateBy { it.id } }
    val unissuedAttendees = remember(state.students, state.passes) {
        val activeStudentIds = state.passes.filter { it.status == PassStatus.ACTIVE.name }.map { it.studentId }.toSet()
        state.students.filter { it.id !in activeStudentIds }
    }

    val filteredPasses = remember(state.passes, studentMap, statusFilter, searchQuery) {
        state.passes.filter { p ->
            val st = studentMap[p.studentId]
            val matchesStatus = statusFilter == null || p.status == statusFilter?.name
            val matchesSearch = searchQuery.isBlank() ||
                p.passCode.contains(searchQuery, ignoreCase = true) ||
                (st?.fullName?.contains(searchQuery, ignoreCase = true) == true)
            matchesStatus && matchesSearch
        }
    }

    val activePairs = remember(state.passes, studentMap) {
        state.passes.filter { it.status == PassStatus.ACTIVE.name }
            .mapNotNull { p -> studentMap[p.studentId]?.let { st -> st to p } }
    }

    val samplePreviewPass = remember(filteredPasses, previewVariant, selectedPreviewPassId) {
        selectedPreviewPassId?.let { id ->
            filteredPasses.firstOrNull { it.id == id }
        } ?: filteredPasses.firstOrNull { it.variant == previewVariant.name }
    }
    val samplePreviewAttendee = samplePreviewPass?.let { studentMap[it.studentId] }

    val effectivePreviewPass = remember(samplePreviewPass, previewVariant, cfg) {
        samplePreviewPass ?: PassEntity(
            id = "preview_pass",
            passCode = "${cfg?.eventIdKey?.takeIf { it.isNotBlank() } ?: "EVT"}-001",
            qrToken = "GD.PREVIEW.SAMPLE",
            studentId = "preview_attendee",
            variant = previewVariant.name,
            status = PassStatus.ACTIVE.name,
            issuedBy = "Preview",
            issuedAt = 0L,
            revokedBy = null,
            revokedAt = null,
            revokeReason = null,
            eventSnapshotHash = "PREVIEW",
            eventIdKey = cfg?.eventIdKey ?: DefaultEventConstants.DEFAULT_EVENT_KEY,
            eventId = state.activeEventId
        )
    }
    val effectivePreviewAttendee = remember(samplePreviewAttendee) {
        samplePreviewAttendee ?: StudentEntity(
            id = "preview_attendee",
            fullName = "Alex Morgan",
            photoUri = null,
            whatsappNumber = "",
            normalizedWhatsapp = "",
            department = "Product & Engineering",
            section = "Speaker",
            semester = Semester.GENERAL.name,
            gender = Gender.UNSPECIFIED.name,
            amountPaidPaisa = 0L,
            cashAmountPaisa = 0L,
            onlineAmountPaisa = 0L,
            paymentMode = PaymentMode.CASH.name,
            paymentDate = "",
            transactionRef = "",
            passStatus = PassStatus.ACTIVE.name,
            attendanceStatus = AttendanceStatus.PENDING.name,
            checkInMethod = CheckInMethod.NONE.name,
            checkInTimestamp = null,
            createdBy = "Preview",
            updatedBy = "Preview",
            createdAt = 0L,
            updatedAt = 0L,
            eventId = state.activeEventId,
            email = "alex@example.org",
            organization = "Keynote Guest",
            registrationNumber = "REG-104",
            roleOrGroup = "Speaker"
        )
    }

    val (logicalW, logicalH) = spec.sizePreset.logicalSize(spec.orientation)
    val ticketAspect = (logicalW / logicalH).coerceIn(0.45f, 3.0f)

    val renderedPassBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = Triple(previewSide, effectivePreviewAttendee, effectivePreviewPass),
        key2 = Triple(cfg, spec, guidelines)
    ) {
        value = withContext(Dispatchers.Default) {
            if (previewSide == PassSidePreview.PASS) {
                PassPdfAndImageExporter.renderPassFrontBitmap(
                    context = context,
                    student = effectivePreviewAttendee,
                    pass = effectivePreviewPass,
                    config = cfg,
                    spec = spec,
                    guidelines = guidelines
                )
            } else {
                PassPdfAndImageExporter.renderPassBackBitmap(
                    context = context,
                    pass = effectivePreviewPass,
                    config = cfg,
                    spec = spec,
                    guidelines = guidelines
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pass_studio_list"),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val activeCount = state.passes.count { it.status == PassStatus.ACTIVE.name }
            val revokedCount = state.passes.count { it.status == PassStatus.REVOKED.name }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Active Passes",
                    value = activeCount.toString(),
                    subtitle = "${unissuedAttendees.size} unissued attendee(s)",
                    badge = spec.orientation.displayName.uppercase(),
                    accentColor = LuxurySuccess,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Revoked / Replaced",
                    value = revokedCount.toString(),
                    subtitle = "${state.passes.count { it.status == PassStatus.SUPERSEDED.name }} superseded",
                    badge = spec.templateId.name.take(8),
                    accentColor = LuxuryWarning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Interactive Pass Preview + Canvas Dragging
        item {
            SovereignCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(spec.templateId.displayName.uppercase(), style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                        Text(spec.theme.displayName, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PassVariant.STANDARD, PassVariant.VIP).forEach { variant ->
                            val selected = previewVariant == variant
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    previewVariant = variant
                                    selectedPreviewPassId = null
                                },
                                label = { Text(if (variant == PassVariant.VIP) "VIP" else "Standard") },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(selected)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PassSidePreview.entries.forEach { side ->
                        val selected = previewSide == side
                        FilterChip(
                            selected = selected,
                            onClick = { previewSide = side },
                            label = { Text(side.label) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(selected),
                            modifier = Modifier.testTag("pass_side_${side.name.lowercase()}")
                        )
                    }
                    FilterChip(
                        selected = dragEditEnabled,
                        onClick = {
                            dragEditEnabled = !dragEditEnabled
                            if (dragEditEnabled && previewSide != PassSidePreview.PASS) {
                                previewSide = PassSidePreview.PASS
                            }
                            if (dragEditEnabled && state.selectedEditorElement == null) {
                                onSelectEditorElement(PassElementType.EVENT_TITLE)
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        label = { Text(if (dragEditEnabled) "Canvas Edit On" else "Drag Elements") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(dragEditEnabled),
                        modifier = Modifier.testTag("pass_canvas_edit_toggle")
                    )
                    SovereignSecondaryButton(
                        text = "Flip",
                        icon = Icons.Default.Flip,
                        onClick = {
                            previewSide = if (previewSide == PassSidePreview.PASS) PassSidePreview.GUIDELINES else PassSidePreview.PASS
                        },
                        modifier = Modifier.testTag("pass_flip_btn")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                PassInteractivePreviewCanvas(
                    bitmap = renderedPassBitmap,
                    spec = spec,
                    isFrontSide = previewSide == PassSidePreview.PASS,
                    dragEditEnabled = dragEditEnabled,
                    selectedElement = state.selectedEditorElement,
                    onSelectElement = onSelectEditorElement,
                    onUpdatePassDesign = onUpdatePassDesign,
                    onCommitPassDesign = onCommitPassDesign,
                    onInspectZoom = { showZoomedPreview = true }
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val printW = (logicalW * PassPdfAndImageExporter.PRINT_SCALE).roundToInt()
                    val printH = (logicalH * PassPdfAndImageExporter.PRINT_SCALE).roundToInt()
                    Text(
                        text = if (dragEditEnabled && previewSide == PassSidePreview.PASS) {
                            "Tap or drag any element on the pass (${state.selectedEditorElement?.displayName ?: "none"} selected)"
                        } else {
                            "${spec.sizePreset.displayName} (${printW}×${printH}px)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LuxuryStoneGrey,
                        modifier = Modifier.weight(1f)
                    )
                    SovereignSecondaryButton(
                        text = "Inspect",
                        icon = Icons.Default.ZoomIn,
                        onClick = { showZoomedPreview = true },
                        modifier = Modifier.testTag("pass_inspect_zoom_btn")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SovereignPrimaryButton(
                        text = "Mint Unissued (${unissuedAttendees.size})",
                        icon = Icons.Default.Badge,
                        enabled = unissuedAttendees.isNotEmpty(),
                        onClick = { onBulkGenerateUnissued(unissuedAttendees.map { it.id }) },
                        modifier = Modifier.testTag("bulk_mint_passes_btn")
                    )
                    SovereignSecondaryButton(
                        text = "2-Side PDF",
                        icon = Icons.Default.PictureAsPdf,
                        enabled = activePairs.isNotEmpty(),
                        onClick = {
                            val prefix = "${cfg?.eventIdKey?.ifBlank { "Event" } ?: "Event"}_Passes"
                            onExportSharePdf(activePairs, prefix) { intent ->
                                context.startActivity(Intent.createChooser(intent, "Share Event Passes PDF"))
                            }
                        },
                        modifier = Modifier.testTag("export_bulk_pdf_btn")
                    )
                    SovereignSecondaryButton(
                        text = "Print",
                        icon = Icons.Default.Print,
                        enabled = activePairs.isNotEmpty(),
                        onClick = {
                            val title = cfg?.eventTitle?.ifBlank { "GatherDesk Event Passes" } ?: "GatherDesk Event Passes"
                            onPrintPasses(activePairs, title)
                        },
                        modifier = Modifier.testTag("print_bulk_passes_btn")
                    )
                }
            }
        }

        // Interactive Customization Studio Controls
        item {
            SovereignCard(contentPadding = PaddingValues(14.dp)) {
                Text("CUSTOMIZATION STUDIO", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                Spacer(modifier = Modifier.height(8.dp))
                LuxurySegmentedTabs(
                    tabs = STUDIO_TABS,
                    selectedIndex = studioTabIndex,
                    onSelectIndex = { studioTabIndex = it },
                    testTagPrefix = "studio_tab"
                )
                Spacer(modifier = Modifier.height(12.dp))
                when (studioTabIndex) {
                    0 -> PassTemplateAndThemeControls(
                        spec = spec,
                        onUpdatePassDesign = onUpdatePassDesign
                    )
                    1 -> PassElementInspectorPanel(
                        spec = spec,
                        selectedElement = state.selectedEditorElement,
                        canUndo = state.passHistory.canUndo,
                        canRedo = state.passHistory.canRedo,
                        onSelectElement = onSelectEditorElement,
                        onUpdatePassDesign = onUpdatePassDesign,
                        onCommitPassDesign = onCommitPassDesign,
                        onUndo = onUndoPassEdit,
                        onRedo = onRedoPassEdit,
                        onResetLayout = onResetPassLayout
                    )
                    else -> PassQrAndBrandingControls(
                        spec = spec,
                        hasCustomLogo = !cfg?.customLogoPath.isNullOrBlank(),
                        onUpdatePassDesign = onUpdatePassDesign,
                        onOpenEventSetup = onOpenEventSetup
                    )
                }
            }
        }

        if (unissuedAttendees.isNotEmpty()) {
            item {
                SovereignCard {
                    Text(
                        text = "ATTENDEES AWAITING PASS (${unissuedAttendees.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = LuxuryWarning
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    unissuedAttendees.take(8).forEachIndexed { idx, attendee ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(attendee.fullName, style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.Medium)
                                val meta = listOf(attendee.organization, attendee.department, attendee.roleOrGroup)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                    .ifBlank { attendee.email.ifBlank { attendee.normalizedWhatsapp.ifBlank { "Registered Attendee" } } }
                                Text(meta, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                            }
                            SovereignSecondaryButton(
                                text = "Mint",
                                onClick = {
                                    onGeneratePass(attendee.id, previewVariant, false)
                                },
                                modifier = Modifier.testTag("mint_pass_${attendee.id}")
                            )
                        }
                        if (idx < unissuedAttendees.take(8).lastIndex) HorizontalDivider(color = LuxuryHairline)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SovereignTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Filter passes by attendee name or pass code"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${state.passes.size})") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(statusFilter == null)
                    )
                    listOf(PassStatus.ACTIVE, PassStatus.REVOKED, PassStatus.SUPERSEDED).forEach { st ->
                        val sel = statusFilter == st
                        FilterChip(
                            selected = sel,
                            onClick = { statusFilter = st },
                            label = { Text(st.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
            }
        }

        if (filteredPasses.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.Badge,
                    title = "No Passes in Selected View",
                    description = "Mint passes for registered attendees to preview, print, or share custom PDF and PNG cards."
                )
            }
        } else {
            items(filteredPasses, key = { it.id }) { pass ->
                val attendee = studentMap[pass.studentId]
                val statusColor = when (pass.status) {
                    PassStatus.ACTIVE.name -> LuxurySuccess
                    PassStatus.REVOKED.name -> LuxuryCritical
                    else -> LuxuryWarning
                }
                val variantLabel = PassVariant.entries.firstOrNull { it.name == pass.variant }?.displayName ?: pass.variant
                SovereignCard(
                    contentPadding = PaddingValues(14.dp),
                    borderColor = if (samplePreviewPass?.id == pass.id) LuxuryMidnightNavy else LuxuryHairline,
                    onClick = {
                        selectedPreviewPassId = pass.id
                        previewVariant = PassVariant.entries.firstOrNull { it.name == pass.variant } ?: PassVariant.STANDARD
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attendee?.fullName ?: "Attendee ${pass.studentId.take(6)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = LuxuryCharcoalInk,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${pass.passCode} · $variantLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuxuryGoldInk
                            )
                        }
                        StatusPill(text = pass.status, color = statusColor)
                    }

                    if (!pass.revokeReason.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Note: ${pass.revokeReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LuxuryStoneGrey
                        )
                    }

                    if (attendee != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SovereignSecondaryButton(
                                text = "Pass PNG",
                                icon = Icons.Default.Share,
                                onClick = {
                                    onExportSharePng(attendee, pass, false) { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Share Official Pass PNG"))
                                    }
                                }
                            )
                            SovereignSecondaryButton(
                                text = "Guidelines PNG",
                                icon = Icons.Default.Share,
                                onClick = {
                                    onExportSharePng(attendee, pass, true) { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Share Event Guidelines PNG"))
                                    }
                                }
                            )
                            SovereignSecondaryButton(
                                text = "PDF",
                                icon = Icons.Default.PictureAsPdf,
                                onClick = {
                                    onExportSharePdf(listOf(attendee to pass), "${pass.passCode}_Pass") { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Share Event Pass PDF"))
                                    }
                                }
                            )
                            SovereignSecondaryButton(
                                text = "Print",
                                icon = Icons.Default.Print,
                                onClick = {
                                    onPrintPasses(listOf(attendee to pass), "${attendee.fullName} Pass")
                                }
                            )
                            SovereignSecondaryButton(
                                text = "Re-mint",
                                icon = Icons.Default.Refresh,
                                onClick = { onGeneratePass(attendee.id, previewVariant, true) }
                            )
                            if (pass.status == PassStatus.ACTIVE.name) {
                                SovereignSecondaryButton(
                                    text = "Revoke",
                                    icon = Icons.Default.Block,
                                    borderColor = LuxuryCritical,
                                    textColor = LuxuryCritical,
                                    onClick = {
                                        revokingPass = pass
                                        revokeReason = ""
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showZoomedPreview && renderedPassBitmap != null) {
        Dialog(
            onDismissRequest = { showZoomedPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            SovereignCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${previewSide.label} · ${spec.templateId.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LuxuryGoldInk
                    )
                    TextButton(onClick = { showZoomedPreview = false }) {
                        Text("Close", color = LuxuryMidnightNavy)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Image(
                        bitmap = renderedPassBitmap!!.asImageBitmap(),
                        contentDescription = "Zoomed Pass Preview",
                        modifier = Modifier
                            .widthIn(min = 420.dp)
                            .width(if (ticketAspect >= 1f) 620.dp else 420.dp)
                            .aspectRatio(ticketAspect)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.FillBounds,
                        filterQuality = FilterQuality.High
                    )
                }
            }
        }
    }

    revokingPass?.let { pass ->
        AlertDialog(
            onDismissRequest = { revokingPass = null },
            containerColor = LuxuryPorcelain,
            title = { Text("Revoke Pass ${pass.passCode}", color = LuxuryCharcoalInk) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Revoked passes are permanently rejected by the offline QR Check-In Scanner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                    SovereignTextField(
                        value = revokeReason,
                        onValueChange = { revokeReason = it },
                        label = "Revocation Reason *"
                    )
                }
            },
            confirmButton = {
                SovereignPrimaryButton(
                    text = "Confirm Revoke",
                    onClick = {
                        onRevokePass(pass.id, revokeReason.ifBlank { "Revoked by organizer" })
                        revokingPass = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { revokingPass = null }) {
                    Text("Cancel", color = LuxuryStoneGrey)
                }
            }
        )
    }
}
