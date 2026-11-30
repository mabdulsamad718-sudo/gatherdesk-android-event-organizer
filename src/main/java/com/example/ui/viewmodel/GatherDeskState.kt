package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.local.AttendanceRecordEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.DefaultEventConstants
import com.example.data.local.EventConfigEntity
import com.example.data.local.EventEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.PassEntity
import com.example.data.local.PaymentTransactionEntity
import com.example.data.local.RefundEntity
import com.example.data.local.StudentEntity
import com.example.data.local.WhatsAppLogEntity
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.Semester
import com.example.data.repository.FinancialSummary
import com.example.data.repository.QrVerificationOutcome
import com.example.pass.PassDesignSpec
import com.example.pass.PassEditorHistory
import com.example.pass.PassElementType
import com.example.pass.PassGuidelinesSpec
import com.example.service.CurrencyUtils
import com.example.service.ImportValidationReport
import com.example.service.ParsedSpreadsheet
import com.example.service.StudentImportField
import java.io.File

@Immutable
data class ExcelImportUiState(
    val spreadsheet: ParsedSpreadsheet? = null,
    val mapping: Map<StudentImportField, Int?> = emptyMap(),
    val validationReport: ImportValidationReport? = null,
    val isImporting: Boolean = false
)

@Immutable
data class SemesterCohortStat(
    val semester: Semester,
    val registeredCount: Int,
    val presentCount: Int,
    val fraction: Float
)

@Immutable
data class DashboardMetrics(
    val totalStudents: Int = 0,
    val presentCount: Int = 0,
    val pendingCount: Int = 0,
    val attendancePercent: Float = 0f,
    val activePasses: Int = 0,
    val revokedPasses: Int = 0,
    val unissuedStudents: Int = 0,
    val confirmedPaymentsCount: Int = 0,
    val splitPaymentsCount: Int = 0,
    val maleCount: Int = 0,
    val femaleCount: Int = 0,
    val semesterStats: List<SemesterCohortStat> = Semester.entries.map { SemesterCohortStat(it, 0, 0, 0f) }
)

@Immutable
data class GatherDeskUiState(
    val eventConfig: EventConfigEntity? = null,
    val events: List<EventEntity> = emptyList(),
    val activeEventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val currencyCode: String = CurrencyUtils.DEFAULT_CURRENCY_CODE,
    val passDesignSpec: PassDesignSpec = PassDesignSpec(),
    val passHistory: PassEditorHistory = PassEditorHistory(PassDesignSpec()),
    val guidelinesSpec: PassGuidelinesSpec = PassGuidelinesSpec(),
    val attendeeFieldPolicy: AttendeeFieldPolicy = AttendeeFieldPolicy(),
    val selectedEditorElement: PassElementType? = null,
    val students: List<StudentEntity> = emptyList(),
    val passes: List<PassEntity> = emptyList(),
    val attendanceRecords: List<AttendanceRecordEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val refunds: List<RefundEntity> = emptyList(),
    val payments: List<PaymentTransactionEntity> = emptyList(),
    val whatsAppLogs: List<WhatsAppLogEntity> = emptyList(),
    val importHistory: List<ImportHistoryEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val dashboardMetrics: DashboardMetrics = DashboardMetrics(),
    val financialSummary: FinancialSummary = FinancialSummary(0, 0, 0, 0, 0, 0, 0, 0),
    val excelImport: ExcelImportUiState = ExcelImportUiState(),
    val lastQrOutcome: QrVerificationOutcome? = null,
    val safetyBackups: List<File> = emptyList(),
    val configPassesOutOfSyncCount: Int = 0,
    val expectedFeePaisa: Long = 0L,
    val pendingPaymentsCount: Int = 0,
    val totalPendingPaisa: Long = 0L,
    val coldStartMs: Long = 0L,
    val isWhatsAppAppInstalled: Boolean = true,
    val bannerMessage: String? = null,
    val errorMessage: String? = null
)
