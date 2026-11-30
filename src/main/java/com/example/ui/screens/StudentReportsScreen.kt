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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.data.model.Semester
import com.example.service.ReportSection
import com.example.service.XlsxEngine
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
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

@Composable
fun StudentReportsScreen(
    state: GatherDeskUiState,
    onExportPdf: (title: String, subtitle: String, sections: List<ReportSection>, (Intent) -> Unit) -> Unit,
    onExportExcelUri: (Uri, List<XlsxEngine.XlsxSheetData>) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var semesterFilter by remember { mutableStateOf<Semester?>(null) }

    val filteredAttendees = remember(state.students, searchQuery, semesterFilter) {
        state.students.filter { st ->
            val matchesQuery = searchQuery.isBlank() ||
                st.fullName.contains(searchQuery, ignoreCase = true) ||
                st.organization.contains(searchQuery, ignoreCase = true) ||
                st.department.contains(searchQuery, ignoreCase = true) ||
                st.email.contains(searchQuery, ignoreCase = true) ||
                st.whatsappNumber.contains(searchQuery, ignoreCase = true)
            matchesQuery && (semesterFilter == null || st.semester == semesterFilter?.name)
        }
    }

    val orgCounts = remember(filteredAttendees) {
        filteredAttendees.groupBy { it.organization.ifBlank { it.department.ifBlank { "Independent" } } }
            .mapValues { it.value.size }
            .entries
            .sortedByDescending { it.value }
    }

    val trackCounts = remember(filteredAttendees) {
        Semester.entries.map { sem -> sem.displayName to filteredAttendees.count { it.semester == sem.name } }
    }

    val reportSections = remember(filteredAttendees, orgCounts, trackCounts) {
        listOf(
            ReportSection(
                "Attendee Registration Summary",
                listOf(
                    "Total Registered Attendees" to filteredAttendees.size.toString(),
                    "Checked-In Attendees" to filteredAttendees.count { it.attendanceStatus == AttendanceStatus.PRESENT.name }.toString(),
                    "Pending Check-Ins" to filteredAttendees.count { it.attendanceStatus != AttendanceStatus.PRESENT.name }.toString()
                )
            ),
            ReportSection(
                "Organization / Role Breakdown",
                orgCounts.map { it.key to "${it.value} attendee(s)" }
            ),
            ReportSection(
                "Track / Tier Breakdown",
                trackCounts.map { it.first to "${it.second} attendee(s)" }
            ),
            ReportSection(
                "Attendee List (Top 100)",
                filteredAttendees.take(100).map { st ->
                    val semLabel = Semester.entries.firstOrNull { it.name == st.semester }?.shortLabel ?: st.semester
                    val contact = st.email.ifBlank { st.normalizedWhatsapp.ifBlank { st.whatsappNumber } }
                    st.fullName to listOf(st.organization, st.department, semLabel, contact)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                }
            )
        )
    }

    val reportSheets = remember(filteredAttendees, orgCounts, trackCounts) {
        listOf(
            XlsxEngine.XlsxSheetData(
                name = "Attendee_Summary",
                headers = listOf("Category", "Group", "Count"),
                rows = orgCounts.map { listOf("Organization/Role", it.key, it.value.toString()) } +
                    trackCounts.map { listOf("Track", it.first, it.second.toString()) }
            ),
            XlsxEngine.XlsxSheetData(
                name = "Attendee_List",
                headers = listOf("Full Name", "Email", "Phone", "Organization", "Role / Dept", "Group", "Track", "Pass Status", "Attendance"),
                rows = filteredAttendees.map { st ->
                    listOf(
                        st.fullName,
                        st.email,
                        st.normalizedWhatsapp.ifBlank { st.whatsappNumber },
                        st.organization,
                        st.department,
                        st.section,
                        st.semester,
                        st.passStatus,
                        st.attendanceStatus
                    )
                }
            )
        )
    }

    val excelSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) onExportExcelUri(uri, reportSheets)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("student_reports_list"),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            SovereignCard(contentPadding = PaddingValues(16.dp)) {
                StatusPill(text = "ATTENDEE ANALYTICS & COHORT REPORTS", color = LuxurySuccess)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Attendee Reports", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                Text(
                    text = "Live organization, role, and track counts with filtered PDF and Excel export.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey
                )
                Spacer(modifier = Modifier.height(10.dp))
                SovereignTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Filter attendees by name, organization, email, or phone",
                    trailingIcon = { Icon(Icons.Default.Search, contentDescription = "Filter", tint = LuxuryStoneGrey) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = semesterFilter == null,
                        onClick = { semesterFilter = null },
                        label = { Text("All Tracks") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(semesterFilter == null)
                    )
                    Semester.entries.forEach { sem ->
                        val sel = semesterFilter == sem
                        FilterChip(
                            selected = sel,
                            onClick = { semesterFilter = if (sel) null else sem },
                            label = { Text(sem.shortLabel) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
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
                                "Attendee Registration Report",
                                "${state.eventConfig?.eventTitle ?: "Your Event Name"} · ${filteredAttendees.size} Registered Attendee(s)",
                                reportSections
                            ) { intent ->
                                context.startActivity(Intent.createChooser(intent, "Share Attendee Report PDF"))
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_report_export_pdf_btn")
                    )
                    SovereignSecondaryButton(
                        text = "Export .xlsx",
                        icon = Icons.Default.TableView,
                        onClick = { excelSaver.launch("GatherDesk_Attendee_Report.xlsx") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_report_export_xlsx_btn")
                    )
                }
            }
        }

        reportSections.forEach { sec ->
            item(key = "sec_${sec.heading}") {
                SovereignCard(contentPadding = PaddingValues(16.dp)) {
                    Text(sec.heading.uppercase(), style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (sec.rows.isEmpty()) {
                        Text("No matching attendee records.", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                    } else {
                        sec.rows.forEachIndexed { idx, (label, value) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk, modifier = Modifier.weight(1f))
                                Text(value, style = MaterialTheme.typography.labelMedium, color = LuxuryMidnightNavy, fontWeight = FontWeight.SemiBold)
                            }
                            if (idx < sec.rows.lastIndex) HorizontalDivider(color = LuxuryHairline)
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
