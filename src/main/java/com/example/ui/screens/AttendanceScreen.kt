package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.StudentEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.CheckInMethod
import com.example.data.model.Semester
import com.example.service.DateTimeUtils
import com.example.ui.theme.EmptyStatePanel
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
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
import java.util.Locale

@Composable
fun AttendanceScreen(
    state: GatherDeskUiState,
    onOpenScanner: () -> Unit,
    onManualAction: (studentId: String, targetStatus: AttendanceStatus, reason: String) -> Unit
) {
    var tabFilter by remember { mutableStateOf<AttendanceStatus?>(null) }
    var semesterFilter by remember { mutableStateOf<Semester?>(null) }
    var methodFilter by remember { mutableStateOf<CheckInMethod?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var displayLimit by remember(tabFilter, semesterFilter, methodFilter, searchQuery) {
        mutableStateOf(50)
    }

    var actionStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var targetActionStatus by remember { mutableStateOf(AttendanceStatus.PRESENT) }
    var reasonInput by remember { mutableStateOf("") }

    val total = state.dashboardMetrics.totalStudents
    val present = state.dashboardMetrics.presentCount
    val pending = state.dashboardMetrics.pendingCount
    val pct = state.dashboardMetrics.attendancePercent
    val tzId = state.eventConfig?.eventTimezone
    val use24Hour = state.eventConfig?.use24HourTime ?: false
    val tzShort = DateTimeUtils.shortTimezoneAbbreviation(tzId)

    val filtered = remember(state.students, tabFilter, semesterFilter, methodFilter, searchQuery) {
        state.students.filter { s ->
            (tabFilter == null || s.attendanceStatus == tabFilter?.name) &&
                (semesterFilter == null || s.semester == semesterFilter?.name) &&
                (methodFilter == null || s.checkInMethod == methodFilter?.name) &&
                (searchQuery.isBlank() ||
                    s.fullName.contains(searchQuery, ignoreCase = true) ||
                    s.email.contains(searchQuery, ignoreCase = true) ||
                    s.organization.contains(searchQuery, ignoreCase = true) ||
                    s.whatsappNumber.contains(searchQuery, ignoreCase = true))
        }
    }
    val visible = remember(filtered, displayLimit) { filtered.take(displayLimit) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Total Attendees",
                    value = total.toString(),
                    subtitle = String.format(Locale.US, "%.1f%% arrived", pct),
                    badge = "ROSTER",
                    accentColor = LuxuryMidnightNavy,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Present / Pending",
                    value = "$present / $pending",
                    subtitle = "${state.attendanceRecords.size} audit event(s)",
                    badge = "LIVE DESK",
                    accentColor = LuxurySuccess,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SovereignPrimaryButton(
                text = "Open QR Gate Scanner",
                icon = Icons.Default.QrCodeScanner,
                onClick = onOpenScanner,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("attendance_open_scanner_btn")
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SovereignTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Lookup attendee by name, email, phone, or organization"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = tabFilter == null,
                        onClick = { tabFilter = null },
                        label = { Text("All ($total)") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(tabFilter == null)
                    )
                    FilterChip(
                        selected = tabFilter == AttendanceStatus.PRESENT,
                        onClick = { tabFilter = AttendanceStatus.PRESENT },
                        label = { Text("Present ($present)") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(tabFilter == AttendanceStatus.PRESENT)
                    )
                    FilterChip(
                        selected = tabFilter == AttendanceStatus.PENDING,
                        onClick = { tabFilter = AttendanceStatus.PENDING },
                        label = { Text("Pending ($pending)") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(tabFilter == AttendanceStatus.PENDING)
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                    listOf(CheckInMethod.QR_SCAN, CheckInMethod.MANUAL_OVERRIDE).forEach { m ->
                        val sel = methodFilter == m
                        FilterChip(
                            selected = sel,
                            onClick = { methodFilter = if (sel) null else m },
                            label = { Text(m.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.FactCheck,
                    title = "No Attendance Records Match",
                    description = "Verified QR scans and manual check-in actions will appear here in real time."
                )
            }
        } else {
            items(visible, key = { it.id }, contentType = { "attendance_row" }) { attendee ->
                val isPresent = attendee.attendanceStatus == AttendanceStatus.PRESENT.name
                val sem = Semester.entries.firstOrNull { it.name == attendee.semester }?.shortLabel ?: attendee.semester
                val sub = listOfNotNull(
                    attendee.organization.takeIf { it.isNotBlank() },
                    sem.takeIf { it.isNotBlank() },
                    attendee.email.ifBlank { attendee.normalizedWhatsapp.ifBlank { attendee.whatsappNumber } }.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                SovereignCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(attendee.fullName, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                            if (sub.isNotBlank()) {
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                            }
                            if (attendee.checkInTimestamp != null) {
                                Text(
                                    text = "Checked in: ${DateTimeUtils.formatShortDateTime(attendee.checkInTimestamp, tzId, use24Hour)} $tzShort (${attendee.checkInMethod})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuxurySuccess
                                )
                            }
                        }
                        StatusPill(
                            text = if (isPresent) "PRESENT" else "PENDING",
                            color = if (isPresent) LuxurySuccess else LuxuryWarning
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (!isPresent) {
                        SovereignSecondaryButton(
                            text = "Manual Check-In",
                            icon = Icons.Default.CheckCircle,
                            onClick = {
                                actionStudent = attendee
                                targetActionStatus = AttendanceStatus.PRESENT
                                reasonInput = "Manual desk verification"
                            },
                            modifier = Modifier.testTag("manual_checkin_${attendee.id}")
                        )
                    } else {
                        SovereignSecondaryButton(
                            text = "Correction (Revert)",
                            icon = Icons.Default.Restore,
                            borderColor = LuxuryCritical,
                            textColor = LuxuryCritical,
                            onClick = {
                                actionStudent = attendee
                                targetActionStatus = AttendanceStatus.PENDING
                                reasonInput = ""
                            },
                            modifier = Modifier.testTag("attendance_override_${attendee.id}")
                        )
                    }
                }
            }
            if (visible.size < filtered.size) {
                item(key = "load_more_attendance") {
                    SovereignSecondaryButton(
                        text = "Load Next 50 (${filtered.size - visible.size} remaining)",
                        onClick = { displayLimit += 50 },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (state.attendanceRecords.isNotEmpty()) {
            item {
                SovereignCard {
                    Text(
                        text = "RECENT CHECK-IN LOG ($tzShort · ${if (use24Hour) "24H" else "12H"})",
                        style = MaterialTheme.typography.labelMedium,
                        color = LuxuryGoldInk
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    state.attendanceRecords.take(8).forEach { rec ->
                        Text(
                            text = "${DateTimeUtils.formatShortDateTime(rec.timestamp, tzId, use24Hour)} · ${rec.terminalLabel} · ${rec.status}${if (rec.isCorrection) " [CORRECTION]" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LuxurySecondaryInk
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
    }

    actionStudent?.let { st ->
        val isCorrection = targetActionStatus == AttendanceStatus.PENDING
        AlertDialog(
            onDismissRequest = { actionStudent = null },
            containerColor = LuxuryPorcelain,
            title = {
                Text(
                    text = if (isCorrection) "Authorized Attendance Correction" else "Manual Check-In",
                    color = LuxuryCharcoalInk
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isCorrection) {
                            "Revert ${st.fullName} to Pending? A mandatory reason is logged in the audit ledger."
                        } else {
                            "Check in ${st.fullName} manually at the check-in desk?"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                    SovereignTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = if (isCorrection) "Correction Reason *" else "Note (Optional)"
                    )
                }
            },
            confirmButton = {
                SovereignPrimaryButton(
                    text = if (isCorrection) "Confirm Correction" else "Check In",
                    enabled = !isCorrection || reasonInput.isNotBlank(),
                    onClick = {
                        onManualAction(st.id, targetActionStatus, reasonInput)
                        actionStudent = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { actionStudent = null }) { Text("Cancel", color = LuxuryStoneGrey) }
            }
        )
    }
}
