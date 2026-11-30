package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EventConfigEntity
import com.example.data.local.PassEntity
import com.example.data.local.StudentEntity
import com.example.data.model.AppModule
import com.example.data.model.AttendanceStatus
import com.example.data.model.PassVariant
import com.example.data.model.WhatsAppDeliveryStatus
import com.example.data.model.WhatsAppTemplateType
import com.example.data.repository.StudentDraft
import com.example.pass.PassDesignSpec
import com.example.pass.PassElementType
import com.example.service.ReportSection
import com.example.service.StudentImportField
import com.example.service.XlsxEngine
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxurySegmentedTabs
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState

private enum class StudentWorkspaceTab(val label: String) {
    HUB("Overview"),
    DIRECTORY("Directory"),
    REGISTER("Register"),
    IMPORT("Import"),
    REPORTS("Reports")
}

@Composable
fun StudentsWorkspaceScreen(
    state: GatherDeskUiState,
    requestedTabIndex: Int,
    requestedTabNonce: Int,
    externalAddStudentNonce: Int,
    onSaveStudent: (StudentDraft, () -> Unit) -> Unit,
    onDeleteStudents: (List<String>) -> Unit,
    onBulkGeneratePasses: (List<String>) -> Unit,
    onPickSpreadsheet: (Uri, String) -> Unit,
    onSaveTemplate: (Uri) -> Unit,
    onExportRosterWorkbook: (Uri, List<XlsxEngine.XlsxSheetData>) -> Unit,
    onUpdateMapping: (StudentImportField, Int?) -> Unit,
    onCommitImport: () -> Unit,
    onClearSession: () -> Unit,
    onExportReportPdf: (title: String, subtitle: String, sections: List<ReportSection>, (Intent) -> Unit) -> Unit
) {
    val allowedTabs = StudentWorkspaceTab.entries
    var selectedIdx by remember {
        mutableIntStateOf(requestedTabIndex.coerceIn(0, allowedTabs.lastIndex))
    }

    LaunchedEffect(requestedTabNonce, requestedTabIndex) {
        if (requestedTabNonce > 0) {
            selectedIdx = requestedTabIndex.coerceIn(0, allowedTabs.lastIndex)
        }
    }

    LaunchedEffect(externalAddStudentNonce) {
        if (externalAddStudentNonce > 0) {
            selectedIdx = allowedTabs.indexOf(StudentWorkspaceTab.REGISTER)
        }
    }

    val activeTab = allowedTabs.getOrElse(selectedIdx) { StudentWorkspaceTab.HUB }
    BackHandler(enabled = activeTab != StudentWorkspaceTab.HUB) {
        selectedIdx = 0
    }

    val tabLabels = remember { allowedTabs.map { it.label } }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySegmentedTabs(
            tabs = tabLabels,
            selectedIndex = selectedIdx.coerceIn(0, tabLabels.lastIndex),
            onSelectIndex = { selectedIdx = it },
            testTagPrefix = "students_tab"
        )

        when (activeTab) {
            StudentWorkspaceTab.HUB -> StudentsWorkspaceHub(
                state = state,
                onSelectTab = { target ->
                    selectedIdx = allowedTabs.indexOf(target)
                }
            )
            StudentWorkspaceTab.DIRECTORY -> StudentsScreen(
                state = state,
                canMintPasses = true,
                externalAddTrigger = 0,
                onSaveStudent = onSaveStudent,
                onDeleteStudents = onDeleteStudents,
                onBulkGeneratePasses = onBulkGeneratePasses
            )
            StudentWorkspaceTab.REGISTER -> ManualStudentRegistrationScreen(
                state = state,
                onSaveStudent = onSaveStudent,
                onCompleted = {
                    selectedIdx = allowedTabs.indexOf(StudentWorkspaceTab.DIRECTORY)
                }
            )
            StudentWorkspaceTab.IMPORT -> ExcelImportScreen(
                state = state,
                onPickSpreadsheet = onPickSpreadsheet,
                onSaveTemplate = onSaveTemplate,
                onExportRosterWorkbook = onExportRosterWorkbook,
                onUpdateMapping = onUpdateMapping,
                onCommitImport = onCommitImport,
                onClearSession = onClearSession
            )
            StudentWorkspaceTab.REPORTS -> StudentReportsScreen(
                state = state,
                onExportPdf = onExportReportPdf,
                onExportExcelUri = onExportRosterWorkbook
            )
        }
    }
}

@Composable
private fun StudentsWorkspaceHub(
    state: GatherDeskUiState,
    onSelectTab: (StudentWorkspaceTab) -> Unit
) {
    val metrics = state.dashboardMetrics
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "students_hub_summary") {
            SovereignCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = "ATTENDEES WORKSPACE", color = LuxuryGoldInk)
                    Text(
                        text = "${metrics.totalStudents} Registered",
                        style = MaterialTheme.typography.labelMedium,
                        color = LuxuryMidnightNavy,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Manage Attendees & Reports", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Browse attendee records, register guests manually, import or export spreadsheets, and generate cohort analytics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey
                )
            }
        }

        item(key = "students_hub_actions") {
            SovereignCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                val actions = remember(metrics.totalStudents, state.importHistory.size, state.currencyCode) {
                    listOf(
                        Triple(
                            "A. Attendee Directory",
                            "Search, filter, inspect profile, edit, and batch pass minting (${metrics.totalStudents} records)",
                            Icons.Default.Groups to StudentWorkspaceTab.DIRECTORY
                        ),
                        Triple(
                            "B. Manual Registration",
                            "Register an individual attendee with customizable fields & ${state.currencyCode} payment tracking",
                            Icons.Default.PersonAdd to StudentWorkspaceTab.REGISTER
                        ),
                        Triple(
                            "C. Excel / CSV Import & Export",
                            "Bulk upload .xlsx/.csv sheets or export full attendee roster (${state.importHistory.size} imports)",
                            Icons.Default.TableChart to StudentWorkspaceTab.IMPORT
                        ),
                        Triple(
                            "D. Attendee Reports",
                            "Organization, category, and arrival summaries with PDF & .xlsx export",
                            Icons.Default.Analytics to StudentWorkspaceTab.REPORTS
                        )
                    )
                }
                actions.forEachIndexed { idx, (title, subtitle, iconAndTab) ->
                    StudentHubActionRow(
                        title = title,
                        subtitle = subtitle,
                        icon = iconAndTab.first,
                        onClick = { onSelectTab(iconAndTab.second) },
                        testTag = "students_hub_${iconAndTab.second.name.lowercase()}"
                    )
                    if (idx < actions.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = LuxuryHairline)
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StudentHubActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    SovereignCard(
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = LuxuryMidnightNavy, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LuxuryGoldInk)
        }
    }
}

@Composable
fun PassesWorkspaceScreen(
    state: GatherDeskUiState,
    requestedTabIndex: Int,
    requestedTabNonce: Int,
    onGeneratePass: (String, PassVariant?, Boolean) -> Unit,
    onBulkGenerateUnissued: (List<String>) -> Unit,
    onRevokePass: (String, String) -> Unit,
    onExportSharePng: (StudentEntity, PassEntity, Boolean, (Intent) -> Unit) -> Unit,
    onExportSharePdf: (List<Pair<StudentEntity, PassEntity>>, String, (Intent) -> Unit) -> Unit,
    onPrintPasses: (List<Pair<StudentEntity, PassEntity>>, String) -> Unit,
    onUpdatePassDesign: (PassDesignSpec, Boolean, Boolean) -> Unit,
    onCommitPassDesign: () -> Unit,
    onUndoPassEdit: () -> Unit,
    onRedoPassEdit: () -> Unit,
    onResetPassLayout: () -> Unit,
    onSelectEditorElement: (PassElementType?) -> Unit,
    onOpenEventSetup: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onManualAttendanceAction: (String, AttendanceStatus, String) -> Unit,
    onQueueWhatsAppPasses: (List<String>, WhatsAppTemplateType) -> Unit,
    onUpdateWhatsAppMessage: (String, String) -> Unit,
    onUpdateWhatsAppStatus: (String, WhatsAppDeliveryStatus, String?) -> Unit,
    onSendWhatsAppViaCloudApi: (String, String) -> Unit,
    onSaveDispatchConfig: (EventConfigEntity) -> Unit
) {
    val allowedModules = remember {
        listOf(AppModule.PASS_STUDIO, AppModule.ATTENDANCE, AppModule.WHATSAPP)
    }

    var selectedIdx by remember {
        mutableIntStateOf(requestedTabIndex.coerceIn(0, allowedModules.lastIndex))
    }

    LaunchedEffect(requestedTabNonce, requestedTabIndex) {
        if (requestedTabNonce > 0) {
            selectedIdx = requestedTabIndex.coerceIn(0, allowedModules.lastIndex)
        }
    }

    val tabLabels = remember { listOf("Pass Studio", "Attendance", "Delivery") }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySegmentedTabs(
            tabs = tabLabels,
            selectedIndex = selectedIdx.coerceIn(0, tabLabels.lastIndex),
            onSelectIndex = { selectedIdx = it },
            testTagPrefix = "passes_tab"
        )

        val activeModule = allowedModules.getOrElse(selectedIdx) { AppModule.PASS_STUDIO }
        when (activeModule) {
            AppModule.PASS_STUDIO -> PassStudioScreen(
                state = state,
                onGeneratePass = onGeneratePass,
                onBulkGenerateUnissued = onBulkGenerateUnissued,
                onRevokePass = onRevokePass,
                onExportSharePng = onExportSharePng,
                onExportSharePdf = onExportSharePdf,
                onPrintPasses = onPrintPasses,
                onUpdatePassDesign = onUpdatePassDesign,
                onCommitPassDesign = onCommitPassDesign,
                onUndoPassEdit = onUndoPassEdit,
                onRedoPassEdit = onRedoPassEdit,
                onResetPassLayout = onResetPassLayout,
                onSelectEditorElement = onSelectEditorElement,
                onOpenEventSetup = onOpenEventSetup
            )
            AppModule.ATTENDANCE -> AttendanceScreen(
                state = state,
                onOpenScanner = onOpenQrScanner,
                onManualAction = onManualAttendanceAction
            )
            AppModule.WHATSAPP -> WhatsAppScreen(
                state = state,
                onQueuePasses = onQueueWhatsAppPasses,
                onUpdateMessage = onUpdateWhatsAppMessage,
                onUpdateStatus = onUpdateWhatsAppStatus,
                onSendViaCloudApi = onSendWhatsAppViaCloudApi,
                onSaveDispatchConfig = onSaveDispatchConfig,
                onExportSharePassPng = { student, pass, onIntent ->
                    onExportSharePng(student, pass, false, onIntent)
                }
            )
            else -> Unit
        }
    }
}
