package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.service.CurrencyUtils
import com.example.service.DateTimeUtils
import com.example.service.StudentImportField
import com.example.service.XlsxEngine
import com.example.ui.theme.EmptyStatePanel
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryStoneSurface
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.MetricTile
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState

@Composable
fun ExcelImportScreen(
    state: GatherDeskUiState,
    onPickSpreadsheet: (Uri, String) -> Unit,
    onSaveTemplate: (Uri) -> Unit,
    onExportRosterWorkbook: (Uri, List<XlsxEngine.XlsxSheetData>) -> Unit = { _, _ -> },
    onUpdateMapping: (StudentImportField, Int?) -> Unit,
    onCommitImport: () -> Unit,
    onClearSession: () -> Unit
) {
    val context = LocalContext.current
    val excelState = state.excelImport
    val currencyCode = state.currencyCode
    val tzId = state.eventConfig?.eventTimezone
    val use24Hour = state.eventConfig?.use24HourTime ?: false

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var name = "import.xlsx"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
            onPickSpreadsheet(uri, name)
        }
    }

    val templateSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) onSaveTemplate(uri)
    }

    val rosterExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) {
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Attendees",
                headers = listOf(
                    "Full Name", "Email", "Phone", "Organization", "Role / Department",
                    "Category / Group", "Registration #", "Track / Tier",
                    "Amount Paid ($currencyCode)", "Payment Mode", "Pass Status", "Attendance"
                ),
                rows = state.students.map { st ->
                    listOf(
                        st.fullName,
                        st.email,
                        st.normalizedWhatsapp.ifBlank { st.whatsappNumber },
                        st.organization,
                        st.department,
                        st.section,
                        st.registrationNumber,
                        st.semester,
                        CurrencyUtils.formatPlainMajorNumber(st.amountPaidPaisa, currencyCode),
                        st.paymentMode,
                        st.passStatus,
                        st.attendanceStatus
                    )
                }
            )
            onExportRosterWorkbook(uri, listOf(sheet))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SovereignCard(borderColor = LuxuryHairline) {
                StatusPill(text = "XLSX & CSV ROSTER ENGINE", color = LuxuryGoldInk)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Import & Export Attendees",
                    style = MaterialTheme.typography.headlineLarge,
                    color = LuxuryCharcoalInk
                )
                Text(
                    text = "Parse .xlsx or .csv sheets, map custom columns, validate international phone & currency amounts, or export the full attendee roster.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LuxuryStoneGrey
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SovereignPrimaryButton(
                        text = "Select .xlsx / .csv",
                        icon = Icons.Default.CloudUpload,
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/octet-stream"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("excel_pick_file_btn")
                    )
                    SovereignSecondaryButton(
                        text = "Template",
                        icon = Icons.Default.Download,
                        onClick = { templateSaver.launch("GatherDesk_Attendee_Template.xlsx") },
                        modifier = Modifier
                            .weight(0.75f)
                            .testTag("excel_download_template_btn")
                    )
                }
                if (state.students.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SovereignSecondaryButton(
                        text = "Export Full Roster (${state.students.size} Attendees .xlsx)",
                        icon = Icons.Default.TableView,
                        onClick = { rosterExporter.launch("GatherDesk_Attendee_Roster.xlsx") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("excel_export_roster_btn")
                    )
                }
            }
        }

        val parsed = excelState.spreadsheet
        val report = excelState.validationReport

        if (parsed == null) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.TableChart,
                    title = "No Spreadsheet Loaded",
                    description = "Download the .xlsx template or pick an existing attendee spreadsheet to preview, map columns, and validate."
                )
            }
        } else {
            if (report != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Total Rows",
                            value = report.totalRows.toString(),
                            subtitle = parsed.fileName,
                            badge = parsed.sheetName,
                            accentColor = LuxuryMidnightNavy,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Valid Rows",
                            value = report.validRows.size.toString(),
                            subtitle = "${report.invalidRows.size} invalid · ${report.duplicateCount} dup",
                            badge = if (report.validRows.isNotEmpty()) "READY" else "NONE",
                            accentColor = if (report.validRows.isNotEmpty()) LuxurySuccess else LuxuryCritical,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SovereignCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WORKBOOK PREVIEW", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                        TextButton(onClick = onClearSession) { Text("Clear", color = LuxuryCritical) }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(LuxuryMidnightNavy)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            parsed.headers.forEach { h ->
                                Text(
                                    text = h,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuxuryOnNavyIvory,
                                    modifier = Modifier.width(120.dp)
                                )
                            }
                        }
                        parsed.rows.take(5).forEach { row ->
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                parsed.headers.indices.forEach { idx ->
                                    Text(
                                        text = row.getOrNull(idx).orEmpty().ifBlank { "—" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LuxurySecondaryInk,
                                        modifier = Modifier.width(120.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                            HorizontalDivider(color = LuxuryHairline)
                        }
                    }
                }
            }

            item {
                SovereignCard {
                    Text("COLUMN MAPPING", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                    Spacer(modifier = Modifier.height(8.dp))
                    StudentImportField.entries.forEach { field ->
                        var expanded by remember { mutableStateOf(false) }
                        val mappedIdx = excelState.mapping[field]
                        val mappedName = mappedIdx?.let { parsed.headers.getOrNull(it) } ?: "Not Mapped"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = field.label + if (field.required) " *" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LuxuryCharcoalInk,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Box {
                                OutlinedButton(onClick = { expanded = true }) {
                                    Text(
                                        text = mappedName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mappedIdx != null) LuxuryMidnightNavy else LuxuryWarning
                                    )
                                }
                                DropdownMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    modifier = Modifier.background(LuxuryPorcelain)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Unmapped", color = LuxuryStoneGrey) },
                                        onClick = {
                                            expanded = false
                                            onUpdateMapping(field, null)
                                        }
                                    )
                                    parsed.headers.forEachIndexed { idx, headerName ->
                                        DropdownMenuItem(
                                            text = { Text(headerName, color = LuxuryCharcoalInk) },
                                            onClick = {
                                                expanded = false
                                                onUpdateMapping(field, idx)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (report != null && report.invalidRows.isNotEmpty()) {
                item {
                    SovereignCard(borderColor = LuxuryCritical.copy(alpha = 0.45f)) {
                        Text(
                            text = "ROW VALIDATION ISSUES (${report.invalidRows.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = LuxuryCritical
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        report.invalidRows.take(12).forEach { err ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LuxuryStoneSurface)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "Row ${err.rowNumber} · ${err.rawName} (${err.rawWhatsapp})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuxuryCharcoalInk
                                )
                                Text(
                                    text = err.errors.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (err.isDuplicate) LuxuryWarning else LuxuryCritical
                                )
                            }
                        }
                    }
                }
            }

            if (report != null) {
                item {
                    SovereignPrimaryButton(
                        text = "Commit ${report.validRows.size} Validated Attendee(s)",
                        enabled = report.validRows.isNotEmpty() && !excelState.isImporting,
                        onClick = onCommitImport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("excel_commit_import_btn")
                    )
                }
            }
        }

        if (state.importHistory.isNotEmpty()) {
            item {
                SovereignCard {
                    Text("IMPORT HISTORY", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.importHistory.take(10).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.fileName, style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                                Text(
                                    text = "${item.validRows} imported · ${item.invalidRows} invalid · ${item.duplicateRows} duplicates",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LuxuryStoneGrey
                                )
                            }
                            Text(
                                text = DateTimeUtils.formatShortDateTime(item.timestamp, tzId, use24Hour),
                                style = MaterialTheme.typography.labelSmall,
                                color = LuxuryGoldInk
                            )
                        }
                        HorizontalDivider(color = LuxuryHairline)
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(20.dp)) }
    }
}
