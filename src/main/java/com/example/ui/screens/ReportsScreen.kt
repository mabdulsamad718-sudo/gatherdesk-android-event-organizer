package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.data.model.PassStatus
import com.example.data.model.Semester
import com.example.security.SecurityUtils
import com.example.service.CurrencyUtils
import com.example.service.DateFormatPreference
import com.example.service.DateTimeUtils
import com.example.service.ReportSection
import com.example.service.XlsxEngine
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class ReportCategory(val title: String) {
    REGISTRATION("Registration"),
    TRACKS("Tracks"),
    ORGANIZATIONS("Organizations"),
    ATTENDANCE("Attendance"),
    PASSES("Pass Status"),
    FINANCIAL("Financial"),
    EXPENSES("Expenses"),
    REFUNDS("Refunds"),
    IMPORTS("Import Logs"),
    ACTIVITY("Activity Audit")
}

@Composable
fun ReportsScreen(
    state: GatherDeskUiState,
    onExportPdf: (title: String, subtitle: String, sections: List<ReportSection>, (Intent) -> Unit) -> Unit,
    onExportExcelUri: (Uri, List<XlsxEngine.XlsxSheetData>) -> Unit
) {
    val context = LocalContext.current
    val categories = ReportCategory.entries
    var selectedCategory by remember { mutableStateOf(ReportCategory.REGISTRATION) }
    var dateFilter by remember { mutableStateOf("") }
    val tzId = state.eventConfig?.eventTimezone
    val use24Hour = state.eventConfig?.use24HourTime ?: false
    val dateStyle = DateFormatPreference.fromStored(state.eventConfig?.dateFormatStyle)

    val computedReport by produceState<Pair<BuiltReportContent, String>?>(
        initialValue = null,
        key1 = selectedCategory,
        key2 = state,
        key3 = dateFilter
    ) {
        value = withContext(Dispatchers.Default) {
            val content = buildReportContent(selectedCategory, state, dateFilter, tzId, use24Hour, dateStyle)
            val hash = SecurityUtils.sha256Hex(
                content.sections.joinToString("|") { s ->
                    s.heading + ":" + s.rows.joinToString(",") { "${it.first}=${it.second}" }
                }
            )
            content to hash
        }
    }

    val reportData = computedReport?.first ?: BuiltReportContent(emptyList(), emptyList())
    val checksum = computedReport?.second ?: ""

    val excelSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportExcelUri(uri, reportData.sheets)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SovereignCard {
                StatusPill(text = "LIVE LEDGER AGGREGATES", color = LuxurySuccess)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Reports & Analytics", style = MaterialTheme.typography.headlineLarge, color = LuxuryCharcoalInk)
                Text(
                    text = "Generate real-time PDF and Excel (.xlsx) reports across event ledgers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey
                )
                Spacer(modifier = Modifier.height(10.dp))
                SovereignTextField(
                    value = dateFilter,
                    onValueChange = { dateFilter = it },
                    label = "Filter by date prefix (optional, e.g., 2026-06)"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.title) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(selected),
                            modifier = Modifier.testTag("report_cat_${cat.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SovereignPrimaryButton(
                        text = "Export PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            onExportPdf(
                                "${selectedCategory.title} Report",
                                "${state.eventConfig?.eventTitle ?: "Your Event Name"} · Scope: ${selectedCategory.title}",
                                reportData.sections
                            ) { intent ->
                                context.startActivity(Intent.createChooser(intent, "Share Report PDF"))
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_export_pdf_btn")
                    )
                    SovereignSecondaryButton(
                        text = "Export .xlsx",
                        icon = Icons.Default.TableView,
                        onClick = {
                            excelSaver.launch("GatherDesk_${selectedCategory.title}_Report.xlsx")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_export_xlsx_btn")
                    )
                }
            }
        }

        reportData.sections.forEach { section ->
            item {
                SovereignCard {
                    Text(section.heading.uppercase(Locale.US), style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (section.rows.isEmpty()) {
                        Text("No records in this category.", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                    } else {
                        section.rows.forEachIndexed { idx, (k, v) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(k, style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk, modifier = Modifier.weight(1f))
                                Text(v, style = MaterialTheme.typography.labelMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                            }
                            if (idx < section.rows.lastIndex) HorizontalDivider(color = LuxuryHairline)
                        }
                    }
                }
            }
        }

        item {
            SovereignCard(contentPadding = PaddingValues(12.dp)) {
                Text("LEDGER SHA-256 CHECKSUM", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                Spacer(modifier = Modifier.height(4.dp))
                Text(checksum, style = MaterialTheme.typography.labelSmall, color = LuxuryStoneGrey)
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

private data class BuiltReportContent(
    val sections: List<ReportSection>,
    val sheets: List<XlsxEngine.XlsxSheetData>
)

private fun buildReportContent(
    category: ReportCategory,
    state: GatherDeskUiState,
    dateFilter: String,
    tzId: String?,
    use24Hour: Boolean,
    dateStyle: DateFormatPreference
): BuiltReportContent {
    val currencyCode = state.currencyCode
    val tzShort = DateTimeUtils.shortTimezoneAbbreviation(tzId)
    val clockLabel = if (use24Hour) "24h" else "12h"
    val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = DateTimeUtils.resolveTimeZone(tzId)
    }
    val attendees = if (dateFilter.isBlank()) state.students else state.students.filter {
        it.paymentDate.contains(dateFilter, ignoreCase = true) ||
            isoFmt.format(java.util.Date(it.createdAt)).startsWith(dateFilter) ||
            DateTimeUtils.formatDateTime(it.createdAt, tzId, use24Hour, dateStyle).contains(dateFilter, ignoreCase = true)
    }

    return when (category) {
        ReportCategory.REGISTRATION -> {
            val summary = ReportSection(
                "Registration Overview",
                listOf(
                    "Total Registered Attendees" to attendees.size.toString(),
                    "Active Passes" to state.passes.count { it.status == PassStatus.ACTIVE.name }.toString(),
                    "Checked In" to attendees.count { it.attendanceStatus == AttendanceStatus.PRESENT.name }.toString()
                )
            )
            val listSec = ReportSection(
                "Registered Attendees",
                attendees.take(50).map { it.fullName to (it.email.ifBlank { it.normalizedWhatsapp.ifBlank { it.organization } }) }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Registration",
                headers = listOf("Full Name", "Email", "Phone", "Organization", "Role / Dept", "Track", "Pass Status", "Attendance"),
                rows = attendees.map {
                    listOf(it.fullName, it.email, it.normalizedWhatsapp.ifBlank { it.whatsappNumber }, it.organization, it.department, it.semester, it.passStatus, it.attendanceStatus)
                }
            )
            BuiltReportContent(listOf(summary, listSec), listOf(sheet))
        }
        ReportCategory.TRACKS -> {
            val rows = Semester.entries.map { sem ->
                val count = attendees.count { it.semester == sem.name }
                sem.displayName to "$count attendee(s)"
            }
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Track_Breakdown",
                headers = listOf("Track / Tier", "Registered Count", "Present Count"),
                rows = Semester.entries.map { sem ->
                    val sub = attendees.filter { it.semester == sem.name }
                    listOf(sem.displayName, sub.size.toString(), sub.count { it.attendanceStatus == AttendanceStatus.PRESENT.name }.toString())
                }
            )
            BuiltReportContent(listOf(ReportSection("Track Distribution", rows)), listOf(sheet))
        }
        ReportCategory.ORGANIZATIONS -> {
            val orgGroups = attendees.groupBy { it.organization.ifBlank { "Independent" } }
                .entries
                .sortedByDescending { it.value.size }
            val rows = orgGroups.map { (org, list) -> org to "${list.size} attendee(s)" }
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Organizations",
                headers = listOf("Organization", "Count"),
                rows = orgGroups.map { listOf(it.key, it.value.size.toString()) }
            )
            BuiltReportContent(listOf(ReportSection("Organization Breakdown", rows)), listOf(sheet))
        }
        ReportCategory.ATTENDANCE -> {
            val present = attendees.count { it.attendanceStatus == AttendanceStatus.PRESENT.name }
            val sec1 = ReportSection(
                "Attendance Metrics",
                listOf(
                    "Total Expected" to attendees.size.toString(),
                    "Present" to present.toString(),
                    "Pending" to (attendees.size - present).toString()
                )
            )
            val sec2 = ReportSection(
                "Recent Attendance Events ($tzShort · $clockLabel)",
                state.attendanceRecords.take(30).map {
                    "${DateTimeUtils.formatShortDateTime(it.timestamp, tzId, use24Hour)} · ${it.terminalLabel}" to "${it.status} (${it.method})"
                }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Attendance",
                headers = listOf("Attendee Name", "Track", "Status", "Method", "Check-In Time ($tzShort)"),
                rows = attendees.map {
                    listOf(
                        it.fullName,
                        it.semester,
                        it.attendanceStatus,
                        it.checkInMethod,
                        it.checkInTimestamp?.let { ts -> DateTimeUtils.formatDateTime(ts, tzId, use24Hour, dateStyle) }.orEmpty()
                    )
                }
            )
            BuiltReportContent(listOf(sec1, sec2), listOf(sheet))
        }
        ReportCategory.PASSES -> {
            val sec = ReportSection(
                "Pass Inventory",
                PassStatus.entries.map { ps ->
                    ps.displayName to state.passes.count { it.status == ps.name }.toString()
                }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Passes",
                headers = listOf("Pass Code", "Variant", "Status", "Issued By", "Issued At ($tzShort)"),
                rows = state.passes.map { listOf(it.passCode, it.variant, it.status, it.issuedBy, DateTimeUtils.formatDateTime(it.issuedAt, tzId, use24Hour, dateStyle)) }
            )
            BuiltReportContent(listOf(sec), listOf(sheet))
        }
        ReportCategory.FINANCIAL -> {
            val f = state.financialSummary
            val sec = ReportSection(
                "Treasury Summary ($currencyCode)",
                listOf(
                    "Gross Collected" to CurrencyUtils.formatMinorUnits(f.totalCollectedPaisa, currencyCode),
                    "Cash Collection" to CurrencyUtils.formatMinorUnits(f.cashCollectedPaisa, currencyCode),
                    "Online Collection" to CurrencyUtils.formatMinorUnits(f.onlineCollectedPaisa, currencyCode),
                    "Present Allocation" to CurrencyUtils.formatMinorUnits(f.presentCollectedPaisa, currencyCode),
                    "Pending Allocation" to CurrencyUtils.formatMinorUnits(f.absentCollectedPaisa, currencyCode),
                    "Total Expenses" to CurrencyUtils.formatMinorUnits(f.totalExpensesPaisa, currencyCode),
                    "Total Refunds" to CurrencyUtils.formatMinorUnits(f.totalRefundsPaisa, currencyCode),
                    "Net Remaining Balance" to CurrencyUtils.formatMinorUnits(f.netRemainingBalancePaisa, currencyCode)
                )
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Financial_Ledger",
                headers = listOf("Metric", "Amount ($currencyCode)"),
                rows = sec.rows.map { listOf(it.first, it.second) }
            )
            BuiltReportContent(listOf(sec), listOf(sheet))
        }
        ReportCategory.EXPENSES -> {
            val expList = if (dateFilter.isBlank()) state.expenses else state.expenses.filter { it.expenseDate.contains(dateFilter, true) }
            val sec = ReportSection(
                "Expense Ledger",
                expList.map { "${it.title} (${it.category})" to CurrencyUtils.formatMinorUnits(it.amountPaisa, currencyCode) }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Expenses",
                headers = listOf("Title", "Category", "Amount ($currencyCode)", "Date", "Recorded By", "Notes"),
                rows = expList.map { listOf(it.title, it.category, CurrencyUtils.formatPlainMajorNumber(it.amountPaisa, currencyCode), it.expenseDate, it.recordedBy, it.notes) }
            )
            BuiltReportContent(listOf(sec), listOf(sheet))
        }
        ReportCategory.REFUNDS -> {
            val sec = ReportSection(
                "Refund Ledger",
                state.refunds.map { "${it.studentNameSnapshot} (${it.reason})" to CurrencyUtils.formatMinorUnits(it.amountPaisa, currencyCode) }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Refunds",
                headers = listOf("Attendee", "Amount ($currencyCode)", "Reason", "Refund Date", "Authorized By"),
                rows = state.refunds.map { listOf(it.studentNameSnapshot, CurrencyUtils.formatPlainMajorNumber(it.amountPaisa, currencyCode), it.reason, it.refundDate, it.authorizedBy) }
            )
            BuiltReportContent(listOf(sec), listOf(sheet))
        }
        ReportCategory.IMPORTS -> {
            val sec = ReportSection(
                "Excel Import Logs",
                state.importHistory.map { "${it.fileName} (${DateTimeUtils.formatShortDateTime(it.timestamp, tzId, use24Hour)})" to "${it.validRows} valid / ${it.invalidRows} err" }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Import_History",
                headers = listOf("File", "Total", "Valid", "Invalid", "Duplicates", "Imported By", "Time ($tzShort)"),
                rows = state.importHistory.map { listOf(it.fileName, it.totalRows.toString(), it.validRows.toString(), it.invalidRows.toString(), it.duplicateRows.toString(), it.importedBy, DateTimeUtils.formatDateTime(it.timestamp, tzId, use24Hour, dateStyle)) }
            )
            BuiltReportContent(listOf(sec), listOf(sheet))
        }
        ReportCategory.ACTIVITY -> {
            val sec = ReportSection(
                "Recent Audit Trail ($tzShort · $clockLabel)",
                state.auditLogs.take(40).map { "${it.action} · ${it.actorName}" to DateTimeUtils.formatShortDateTime(it.timestamp, tzId, use24Hour) }
            )
            val sheet = XlsxEngine.XlsxSheetData(
                name = "Audit_Logs",
                headers = listOf("Actor", "Action", "Module", "Details", "Timestamp ($tzShort)"),
                rows = state.auditLogs.map { listOf(it.actorName, it.action, it.module, it.details, DateTimeUtils.formatDateTime(it.timestamp, tzId, use24Hour, dateStyle)) }
            )
            BuiltReportContent(listOf(sec), listOf(sheet))
        }
    }
}
