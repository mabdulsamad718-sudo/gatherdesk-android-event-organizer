package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AttendanceRecordEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.DefaultEventConstants
import com.example.data.local.EventConfigEntity
import com.example.data.local.EventEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GatherDeskDatabase
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.PassEntity
import com.example.data.local.PaymentTransactionEntity
import com.example.data.local.RefundEntity
import com.example.data.local.StudentEntity
import com.example.data.local.WhatsAppLogEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.EventCategory
import com.example.data.model.Gender
import com.example.data.model.PassStatus
import com.example.data.model.PassVariant
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import com.example.data.model.WhatsAppDeliveryStatus
import com.example.data.model.WhatsAppTemplateType
import com.example.data.repository.AuthAndConfigRepository
import com.example.data.repository.FinanceAndBackupRepository
import com.example.data.repository.QrVerificationOutcome
import com.example.data.repository.StudentAndOperationsRepository
import com.example.data.repository.StudentDraft
import com.example.pass.PassDesignSpec
import com.example.pass.PassEditorHistory
import com.example.pass.PassElementType
import com.example.pass.PassGuidelinesSpec
import com.example.pass.PassTemplateFactory
import com.example.security.SecurityUtils
import com.example.service.BackupRestoreService
import com.example.service.CurrencyUtils
import com.example.service.PassPdfAndImageExporter
import com.example.service.PassTemplateRenderer
import com.example.service.ReportPdfExporter
import com.example.service.ReportSection
import com.example.service.StudentImportField
import com.example.service.XlsxEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class GatherDeskViewModel(
    private val appContext: Context,
    private val authRepo: AuthAndConfigRepository,
    private val opsRepo: StudentAndOperationsRepository,
    private val financeRepo: FinanceAndBackupRepository
) : ViewModel() {

    private val createdElapsedMs = SystemClock.elapsedRealtime()
    private val coldStartDurationMs = MutableStateFlow(0L)
    private val excelState = MutableStateFlow(ExcelImportUiState())
    private val qrOutcomeState = MutableStateFlow<QrVerificationOutcome?>(null)
    private val safetyBackupsState = MutableStateFlow<List<File>>(emptyList())
    private val isWhatsAppInstalledCached = opsRepo.isWhatsAppInstalled()
    private val expectedFeePaisaState = MutableStateFlow(0L)
    private val bannerMessageState = MutableStateFlow<String?>(null)
    private val errorMessageState = MutableStateFlow<String?>(null)
    private val selectedEditorElementState = MutableStateFlow<PassElementType?>(null)
    private val passHistoryByEventState = MutableStateFlow<Map<String, PassEditorHistory>>(emptyMap())

    private val coreDataFlow = combine(
        authRepo.eventConfigFlow,
        opsRepo.studentsFlow,
        opsRepo.passesFlow,
        opsRepo.attendanceFlow,
        financeRepo.expensesFlow
    ) { config, students, passes, attendance, expenses ->
        CoreBundle(config, students, passes, attendance, expenses)
    }

    private val opsExtraFlow = combine(
        financeRepo.refundsFlow,
        opsRepo.whatsAppLogsFlow,
        opsRepo.importHistoryFlow,
        financeRepo.paymentsFlow,
        authRepo.auditLogsFlow
    ) { refunds, waLogs, imports, payments, audits ->
        OpsExtraBundle(refunds, waLogs, imports, payments, audits)
    }

    private val editorMetaFlow = combine(
        authRepo.eventsFlow,
        passHistoryByEventState,
        selectedEditorElementState
    ) { events, historyMap, selectedEl ->
        EditorMetaBundle(events, historyMap, selectedEl)
    }

    private val transientFlow = combine(
        excelState,
        qrOutcomeState,
        safetyBackupsState,
        expectedFeePaisaState,
        editorMetaFlow
    ) { excel, qr, backups, expectedFee, editorMeta ->
        TransientBundle(excel, qr, backups, expectedFee, editorMeta)
    }

    private val metaFlow = combine(
        bannerMessageState,
        errorMessageState,
        coldStartDurationMs
    ) { banner, error, ms ->
        MetaBundle(banner, error, ms)
    }

    val uiState: StateFlow<GatherDeskUiState> = combine(
        coreDataFlow,
        opsExtraFlow,
        transientFlow,
        metaFlow
    ) { core, ops, tr, meta ->
        val config = core.config
        val activeEventId = config?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
            ?: DefaultEventConstants.DEFAULT_EVENT_UUID
        val currencyCode = CurrencyUtils.resolveCurrency(config?.currencyCode).code

        val eventStudents = core.students.filter { it.eventId == activeEventId }
        val eventPasses = core.passes.filter { it.eventId == activeEventId }
        val eventAttendance = core.attendance.filter { it.eventId == activeEventId }
        val eventExpenses = core.expenses.filter { it.eventId == activeEventId }
        val eventRefunds = ops.refunds.filter { it.eventId == activeEventId }
        val eventPayments = ops.payments.filter { it.eventId == activeEventId }
        val eventWaLogs = ops.waLogs.filter { it.eventId == activeEventId }
        val eventImports = ops.imports.filter { it.eventId == activeEventId }
        val eventAudits = ops.audits.filter { it.eventId == activeEventId }

        val dashMetrics = computeDashboardMetrics(eventStudents, eventPasses)
        val finSummary = financeRepo.computeFinancialSummary(eventStudents, eventExpenses, eventRefunds, eventPayments)
        val currentHash = authRepo.computeConfigSnapshotHash(config)
        val outOfSyncCount = eventPasses.count {
            it.status == PassStatus.ACTIVE.name && it.eventSnapshotHash != currentHash
        }

        val resolvedDesignSpec = PassTemplateRenderer.resolveSpec(config)
        val historyForEvent = tr.editorMeta.historyByEvent[activeEventId]
            ?: PassEditorHistory(resolvedDesignSpec)
        val effectivePassSpec = historyForEvent.current
        val guidelinesSpec = PassTemplateRenderer.resolveGuidelines(config)
        val fieldPolicy = AttendeeFieldPolicy.fromJson(config?.attendeeFieldPolicyJson)

        val configuredFee = if (config?.isFreeEvent == true) {
            0L
        } else {
            config?.registrationFeeMinor?.takeIf { it > 0L } ?: tr.expectedFeePaisa
        }
        val pendingCount = if (configuredFee > 0L) {
            eventStudents.count { it.amountPaidPaisa < configuredFee }
        } else {
            0
        }
        val totalPendingPaisa = if (configuredFee > 0L) {
            eventStudents.sumOf { (configuredFee - it.amountPaidPaisa).coerceAtLeast(0L) }
        } else {
            0L
        }

        GatherDeskUiState(
            eventConfig = config,
            events = tr.editorMeta.events,
            activeEventId = activeEventId,
            currencyCode = currencyCode,
            passDesignSpec = effectivePassSpec,
            passHistory = historyForEvent,
            guidelinesSpec = guidelinesSpec,
            attendeeFieldPolicy = fieldPolicy,
            selectedEditorElement = tr.editorMeta.selectedElement,
            students = eventStudents,
            passes = eventPasses,
            attendanceRecords = eventAttendance,
            expenses = eventExpenses,
            refunds = eventRefunds,
            payments = eventPayments,
            whatsAppLogs = eventWaLogs,
            importHistory = eventImports,
            auditLogs = eventAudits,
            dashboardMetrics = dashMetrics,
            financialSummary = finSummary,
            excelImport = tr.excel,
            lastQrOutcome = tr.qr,
            safetyBackups = tr.backups,
            configPassesOutOfSyncCount = outOfSyncCount,
            expectedFeePaisa = configuredFee,
            pendingPaymentsCount = pendingCount,
            totalPendingPaisa = totalPendingPaisa,
            coldStartMs = meta.coldStartMs,
            isWhatsAppAppInstalled = isWhatsAppInstalledCached,
            bannerMessage = meta.banner,
            errorMessage = meta.error
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GatherDeskUiState()
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.ensureSeeded()
            expectedFeePaisaState.value = SecurityUtils.getExpectedFeePaisa(appContext)
            coldStartDurationMs.value = (SystemClock.elapsedRealtime() - createdElapsedMs).coerceAtLeast(1L)
        }
    }

    fun refreshSafetyBackups() {
        viewModelScope.launch(Dispatchers.IO) {
            safetyBackupsState.value = BackupRestoreService.listSafetyBackups(appContext)
        }
    }

    private fun computeDashboardMetrics(students: List<StudentEntity>, passes: List<PassEntity>): DashboardMetrics {
        val total = students.size
        var present = 0
        var confirmedPay = 0
        var splitPay = 0
        var male = 0
        var female = 0
        val semCounts = IntArray(Semester.entries.size)
        val semPresent = IntArray(Semester.entries.size)

        for (s in students) {
            val isPres = s.attendanceStatus == AttendanceStatus.PRESENT.name
            if (isPres) present++
            if (s.amountPaidPaisa > 0L) confirmedPay++
            if (s.paymentMode == PaymentMode.CASH_ONLINE.name) splitPay++
            if (s.gender == Gender.MALE.name) male++ else if (s.gender == Gender.FEMALE.name) female++
            val semIdx = when (s.semester) {
                Semester.SEM_1.name -> 0
                Semester.SEM_2.name -> 1
                Semester.SEM_3.name -> 2
                Semester.SEM_4.name -> 3
                Semester.SEM_5.name -> 4
                else -> -1
            }
            if (semIdx >= 0) {
                semCounts[semIdx]++
                if (isPres) semPresent[semIdx]++
            }
        }

        var activePassCount = 0
        var revokedPassCount = 0
        val activeStudentIds = HashSet<String>(passes.size)
        for (p in passes) {
            when (p.status) {
                PassStatus.ACTIVE.name -> {
                    activePassCount++
                    activeStudentIds.add(p.studentId)
                }
                PassStatus.REVOKED.name -> revokedPassCount++
            }
        }

        val unissuedCount = students.count { it.id !in activeStudentIds }
        val pct = if (total > 0) (present * 100f / total) else 0f
        val semStats = Semester.entries.mapIndexed { idx, sem ->
            val count = semCounts[idx]
            SemesterCohortStat(
                semester = sem,
                registeredCount = count,
                presentCount = semPresent[idx],
                fraction = if (total > 0) count.toFloat() / total else 0f
            )
        }

        return DashboardMetrics(
            totalStudents = total,
            presentCount = present,
            pendingCount = total - present,
            attendancePercent = pct,
            activePasses = activePassCount,
            revokedPasses = revokedPassCount,
            unissuedStudents = unissuedCount,
            confirmedPaymentsCount = confirmedPay,
            splitPaymentsCount = splitPay,
            maleCount = male,
            femaleCount = female,
            semesterStats = semStats
        )
    }

    fun clearMessages() {
        bannerMessageState.value = null
        errorMessageState.value = null
    }

    // Multi-event Management
    fun createEvent(
        title: String,
        category: EventCategory,
        currencyCode: String,
        isFreeEvent: Boolean,
        registrationFeeMinor: Long,
        eventTimezone: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.createEvent(title, category, currencyCode, isFreeEvent, registrationFeeMinor, eventTimezone)
                .onSuccess { ev ->
                    qrOutcomeState.value = null
                    excelState.value = ExcelImportUiState()
                    selectedEditorElementState.value = null
                    bannerMessageState.value = "Created and switched to '${ev.title}'."
                }
                .onFailure { errorMessageState.value = it.message ?: "Unable to create event." }
        }
    }

    fun switchEvent(eventId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.switchActiveEvent(eventId)
                .onSuccess { cfg ->
                    qrOutcomeState.value = null
                    excelState.value = ExcelImportUiState()
                    selectedEditorElementState.value = null
                    bannerMessageState.value = "Active event: ${cfg.eventTitle}"
                }
                .onFailure { errorMessageState.value = it.message ?: "Unable to switch event." }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.deleteEvent(eventId)
                .onSuccess {
                    qrOutcomeState.value = null
                    excelState.value = ExcelImportUiState()
                    selectedEditorElementState.value = null
                    bannerMessageState.value = "Event removed."
                }
                .onFailure { errorMessageState.value = it.message ?: "Unable to delete event." }
        }
    }

    // Custom Logo & Brand Settings
    fun uploadCustomLogo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.saveCustomLogo(uri)
                .onSuccess { bannerMessageState.value = "Custom event logo saved." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to import logo." }
        }
    }

    fun removeCustomLogo() {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.removeCustomLogo()
                .onSuccess { bannerMessageState.value = "Custom event logo removed." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to remove logo." }
        }
    }

    // Pass Customization Editor & Undo/Redo
    fun selectEditorElement(type: PassElementType?) {
        selectedEditorElementState.value = type
    }

    fun updatePassDesign(spec: PassDesignSpec, recordHistory: Boolean = true, persistNow: Boolean = true) {
        val snapshot = uiState.value
        val activeId = snapshot.activeEventId
        val baseHistory = passHistoryByEventState.value[activeId]
            ?: PassEditorHistory(snapshot.passDesignSpec)
        val nextHistory = if (recordHistory) {
            baseHistory.push(spec)
        } else {
            baseHistory.copy(current = spec)
        }
        passHistoryByEventState.value = passHistoryByEventState.value + (activeId to nextHistory)
        if (persistNow) {
            viewModelScope.launch(Dispatchers.IO) {
                authRepo.savePassDesign(spec)
                    .onFailure { errorMessageState.value = it.message ?: "Unable to save pass layout." }
            }
        }
    }

    fun commitPassDesignPersistence() {
        val current = uiState.value.passDesignSpec
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.savePassDesign(current)
                .onFailure { errorMessageState.value = it.message ?: "Unable to save pass layout." }
        }
    }

    fun undoPassEdit() {
        val snapshot = uiState.value
        val activeId = snapshot.activeEventId
        val baseHistory = passHistoryByEventState.value[activeId]
            ?: PassEditorHistory(snapshot.passDesignSpec)
        if (!baseHistory.canUndo) return
        val nextHistory = baseHistory.undo()
        passHistoryByEventState.value = passHistoryByEventState.value + (activeId to nextHistory)
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.savePassDesign(nextHistory.current)
        }
    }

    fun redoPassEdit() {
        val snapshot = uiState.value
        val activeId = snapshot.activeEventId
        val baseHistory = passHistoryByEventState.value[activeId]
            ?: PassEditorHistory(snapshot.passDesignSpec)
        if (!baseHistory.canRedo) return
        val nextHistory = baseHistory.redo()
        passHistoryByEventState.value = passHistoryByEventState.value + (activeId to nextHistory)
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.savePassDesign(nextHistory.current)
        }
    }

    fun resetPassLayout() {
        val current = uiState.value.passDesignSpec
        val resetSpec = PassTemplateFactory.createDefaultSpec(
            templateId = current.templateId,
            orientation = current.orientation,
            theme = current.theme,
            sizePreset = current.sizePreset,
            qrEnabled = current.qrEnabled,
            includeGatherDeskBranding = current.includeGatherDeskBranding
        )
        updatePassDesign(resetSpec, recordHistory = true, persistNow = true)
        bannerMessageState.value = "Pass layout reset to ${current.templateId.displayName} defaults."
    }

    fun updateGuidelines(guidelines: PassGuidelinesSpec) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.saveGuidelines(guidelines)
                .onSuccess { bannerMessageState.value = "Event guidelines saved." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to save guidelines." }
        }
    }

    fun updateFieldPolicy(policy: AttendeeFieldPolicy) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.saveAttendeeFieldPolicy(policy)
                .onSuccess { bannerMessageState.value = "Attendee form policy updated." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to update form policy." }
        }
    }

    // Attendees CRUD
    fun saveStudent(draft: StudentDraft, onSaved: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.saveStudent(draft)
                .onSuccess {
                    bannerMessageState.value = "Saved ${it.fullName}"
                    withContext(Dispatchers.Main) { onSaved() }
                }
                .onFailure { errorMessageState.value = it.message ?: "Unable to save attendee." }
        }
    }

    fun deleteStudents(ids: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.deleteStudents(ids)
                .onSuccess { bannerMessageState.value = "Deleted $it attendee record(s)." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to delete attendees." }
        }
    }

    // Excel / CSV Ingestion
    fun loadSpreadsheetFromUri(uri: Uri, displayName: String) {
        val snapshot = uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    XlsxEngine.parseSpreadsheet(displayName, input)
                } ?: throw IllegalStateException("Could not open selected file.")
            }.onSuccess { parsed ->
                val autoMap = XlsxEngine.autoMapHeaders(parsed.headers)
                val existingNumbers = snapshot.students.map { it.normalizedWhatsapp }.filter { it.isNotBlank() }.toSet()
                val report = XlsxEngine.validateRows(
                    rows = parsed.rows,
                    mapping = autoMap,
                    existingNormalizedNumbers = existingNumbers,
                    currencyCode = snapshot.currencyCode,
                    defaultCountryCode = snapshot.eventConfig?.waCountryCode ?: "+1",
                    fieldPolicy = snapshot.attendeeFieldPolicy,
                    isFreeEvent = snapshot.eventConfig?.isFreeEvent ?: false
                )
                excelState.value = ExcelImportUiState(
                    spreadsheet = parsed,
                    mapping = autoMap,
                    validationReport = report
                )
            }.onFailure {
                errorMessageState.value = "Spreadsheet parse error: ${it.message}"
            }
        }
    }

    fun updateColumnMapping(field: StudentImportField, columnIndex: Int?) {
        val current = excelState.value
        val parsed = current.spreadsheet ?: return
        val snapshot = uiState.value
        viewModelScope.launch(Dispatchers.Default) {
            val updatedMap = current.mapping.toMutableMap().apply { this[field] = columnIndex }
            val existingNumbers = snapshot.students.map { it.normalizedWhatsapp }.filter { it.isNotBlank() }.toSet()
            val report = XlsxEngine.validateRows(
                rows = parsed.rows,
                mapping = updatedMap,
                existingNormalizedNumbers = existingNumbers,
                currencyCode = snapshot.currencyCode,
                defaultCountryCode = snapshot.eventConfig?.waCountryCode ?: "+1",
                fieldPolicy = snapshot.attendeeFieldPolicy,
                isFreeEvent = snapshot.eventConfig?.isFreeEvent ?: false
            )
            excelState.value = current.copy(mapping = updatedMap, validationReport = report)
        }
    }

    fun clearExcelSession() {
        excelState.value = ExcelImportUiState()
    }

    fun commitExcelImport() {
        val current = excelState.value
        val parsed = current.spreadsheet ?: return
        val report = current.validationReport ?: return
        viewModelScope.launch(Dispatchers.IO) {
            excelState.value = current.copy(isImporting = true)
            opsRepo.importValidatedStudents(
                fileName = parsed.fileName,
                totalRows = report.totalRows,
                validRows = report.validRows,
                invalidCount = report.invalidRows.size,
                duplicateCount = report.duplicateCount
            ).onSuccess { count ->
                excelState.value = ExcelImportUiState()
                bannerMessageState.value = "Imported $count attendee(s) from ${parsed.fileName}."
            }.onFailure {
                excelState.value = current.copy(isImporting = false)
                errorMessageState.value = it.message ?: "Import failed."
            }
        }
    }

    fun writeImportTemplateToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    XlsxEngine.writeImportTemplateXlsx(out)
                } ?: throw IllegalStateException("Cannot open destination URI.")
            }.onSuccess {
                bannerMessageState.value = "Attendee import .xlsx template saved."
            }.onFailure {
                errorMessageState.value = it.message ?: "Failed to save template."
            }
        }
    }

    // Passes & Printing
    fun generatePass(studentId: String, variantOverride: PassVariant?, regenerate: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.generatePassForStudent(studentId, variantOverride, regenerate)
                .onSuccess { bannerMessageState.value = "Pass ${it.passCode} active." }
                .onFailure { errorMessageState.value = it.message ?: "Pass generation failed." }
        }
    }

    fun generateBulkPasses(studentIds: List<String>, regenerateExisting: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.generateBulkPasses(studentIds, regenerateExisting)
                .onSuccess { count -> bannerMessageState.value = "Minted $count event pass(es)." }
                .onFailure { errorMessageState.value = it.message ?: "Bulk pass generation failed." }
        }
    }

    fun revokePass(passId: String, reason: String) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.revokePass(passId, reason)
                .onSuccess { bannerMessageState.value = "Pass revoked." }
                .onFailure { errorMessageState.value = it.message ?: "Revocation failed." }
        }
    }

    fun exportAndSharePassPng(
        student: StudentEntity,
        pass: PassEntity,
        isBack: Boolean = false,
        onReadyIntent: (Intent) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val cfg = uiState.value.eventConfig
                val file = PassPdfAndImageExporter.exportPassPng(appContext, student, pass, cfg, isBack)
                val sideTitle = if (isBack) "Back" else "Front"
                val eventLabel = cfg?.eventTitle?.ifBlank { "GatherDesk Event" } ?: "GatherDesk Event"
                PassPdfAndImageExporter.buildShareFileIntent(appContext, file, "image/png", "$eventLabel Pass ${pass.passCode} ($sideTitle)")
            }.onSuccess { intent ->
                withContext(Dispatchers.Main) { onReadyIntent(intent) }
            }.onFailure {
                errorMessageState.value = it.message ?: "Failed to render pass PNG."
            }
        }
    }

    fun exportAndSharePassesPdf(items: List<Pair<StudentEntity, PassEntity>>, prefix: String, onReadyIntent: (Intent) -> Unit) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = PassPdfAndImageExporter.exportPassesPdf(appContext, items, uiState.value.eventConfig, prefix)
                PassPdfAndImageExporter.buildShareFileIntent(appContext, file, "application/pdf", "GatherDesk Passes ($prefix)")
            }.onSuccess { intent ->
                withContext(Dispatchers.Main) { onReadyIntent(intent) }
            }.onFailure {
                errorMessageState.value = it.message ?: "Failed to export passes PDF."
            }
        }
    }

    fun printPasses(activityContext: Context, items: List<Pair<StudentEntity, PassEntity>>, jobName: String) {
        if (items.isEmpty()) return
        PassPdfAndImageExporter.printPasses(
            context = activityContext,
            items = items,
            config = uiState.value.eventConfig,
            jobName = jobName
        ).onFailure {
            errorMessageState.value = it.message ?: "Unable to start print job."
        }
    }

    // QR & Attendance
    fun verifyQrToken(rawToken: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = opsRepo.verifyAndCheckInQr(rawToken)
            qrOutcomeState.value = outcome
        }
    }

    fun clearQrOutcome() {
        qrOutcomeState.value = null
    }

    fun manualAttendanceAction(studentId: String, targetStatus: AttendanceStatus, reason: String) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.manualCheckInOrCorrect(studentId, targetStatus, reason)
                .onSuccess { bannerMessageState.value = "Attendance updated to ${targetStatus.displayName}." }
                .onFailure { errorMessageState.value = it.message ?: "Attendance update failed." }
        }
    }

    // Messaging Dispatch
    fun queueWhatsAppPasses(
        studentIds: List<String>,
        templateType: WhatsAppTemplateType = WhatsAppTemplateType.PASS_DELIVERY
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.queueWhatsAppDispatch(studentIds, templateType)
                .onSuccess { bannerMessageState.value = "Prepared $it ${templateType.displayName} dispatch item(s)." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to queue message dispatch." }
        }
    }

    fun updateWhatsAppMessage(logId: String, newBody: String) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.updateWhatsAppMessage(logId, newBody)
                .onSuccess { bannerMessageState.value = "Updated message for ${it.recipientName}." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to update message." }
        }
    }

    fun updateWhatsAppDeliveryStatus(logId: String, status: WhatsAppDeliveryStatus, errorNote: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.markWhatsAppStatus(logId, status, errorNote)
                .onSuccess { bannerMessageState.value = "Marked ${it.recipientName}: ${status.displayName}" }
                .onFailure { errorMessageState.value = it.message ?: "Failed to update message status." }
        }
    }

    fun sendWhatsAppViaCloudApi(logId: String, bearerToken: String) {
        viewModelScope.launch(Dispatchers.IO) {
            opsRepo.sendViaWhatsAppCloudApi(logId, bearerToken)
                .onSuccess { bannerMessageState.value = "Cloud API accepted message for ${it.recipientName}." }
                .onFailure { errorMessageState.value = it.message ?: "Cloud API dispatch failed." }
        }
    }

    // Finance (Append-only Payments, Expenses, Refunds, Configurable Fee)
    fun updateExpectedFeePaisa(feePaisa: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = feePaisa.coerceAtLeast(0L)
            val snapshot = uiState.value
            val currency = snapshot.currencyCode
            SecurityUtils.setExpectedFeePaisa(appContext, clean)
            expectedFeePaisaState.value = clean
            snapshot.eventConfig?.let { cfg ->
                authRepo.updateEventConfig(
                    cfg.copy(
                        isFreeEvent = clean == 0L,
                        registrationFeeMinor = clean
                    )
                )
            }
            bannerMessageState.value = if (clean > 0L) {
                "Registration fee updated to ${CurrencyUtils.formatMinorUnits(clean, currency)}."
            } else {
                "Event configured as Free / custom contribution."
            }
        }
    }

    fun recordPaymentTransaction(
        studentId: String,
        paymentMode: PaymentMode,
        amountPaisa: Long,
        cashAmountPaisa: Long,
        onlineAmountPaisa: Long,
        paymentDate: String,
        transactionRef: String,
        isReversal: Boolean,
        reversesPaymentId: String? = null,
        reasonNote: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            financeRepo.recordPaymentTransaction(
                studentId = studentId,
                paymentMode = paymentMode,
                amountPaisa = amountPaisa,
                cashAmountPaisa = cashAmountPaisa,
                onlineAmountPaisa = onlineAmountPaisa,
                paymentDate = paymentDate,
                transactionRef = transactionRef,
                isReversal = isReversal,
                reversesPaymentId = reversesPaymentId,
                reasonNote = reasonNote
            )
                .onSuccess { bannerMessageState.value = if (isReversal) "Payment reversal recorded." else "Payment transaction appended." }
                .onFailure { errorMessageState.value = it.message ?: "Payment transaction failed." }
        }
    }

    fun saveExpense(existingId: String?, title: String, category: String, amountPaisa: Long, date: String, notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            financeRepo.saveExpense(existingId, title, category, amountPaisa, date, notes)
                .onSuccess { bannerMessageState.value = "Saved expense: ${it.title}" }
                .onFailure { errorMessageState.value = it.message ?: "Unable to save expense." }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            financeRepo.deleteExpense(expenseId)
                .onSuccess { bannerMessageState.value = "Expense removed." }
                .onFailure { errorMessageState.value = it.message ?: "Unable to delete expense." }
        }
    }

    fun issueRefund(studentId: String, amountPaisa: Long, reason: String, date: String, revokePass: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            financeRepo.issueRefund(studentId, amountPaisa, reason, date, revokePass)
                .onSuccess { bannerMessageState.value = "Refund recorded for ${it.studentNameSnapshot}." }
                .onFailure { errorMessageState.value = it.message ?: "Refund failed." }
        }
    }

    // Reports Export
    fun exportReportPdfAndShare(
        title: String,
        subtitle: String,
        sections: List<ReportSection>,
        onReadyIntent: (Intent) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = ReportPdfExporter.exportReportPdf(
                    context = appContext,
                    title = title,
                    subtitle = subtitle,
                    generatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    config = uiState.value.eventConfig,
                    sections = sections
                )
                PassPdfAndImageExporter.buildShareFileIntent(appContext, file, "application/pdf", "GatherDesk Report: $title")
            }.onSuccess { intent ->
                withContext(Dispatchers.Main) { onReadyIntent(intent) }
            }.onFailure {
                errorMessageState.value = it.message ?: "Failed to generate PDF report."
            }
        }
    }

    fun exportWorkbookToUri(uri: Uri, sheets: List<XlsxEngine.XlsxSheetData>) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    XlsxEngine.writeWorkbookXlsx(out, sheets)
                } ?: throw IllegalStateException("Could not open destination URI.")
            }.onSuccess {
                bannerMessageState.value = "Excel workbook exported successfully."
            }.onFailure {
                errorMessageState.value = it.message ?: "Excel export failed."
            }
        }
    }

    // Settings & Backup
    fun updateEventConfig(config: EventConfigEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepo.updateEventConfig(config)
                .onSuccess { bannerMessageState.value = "Event configuration saved." }
                .onFailure { errorMessageState.value = it.message ?: "Failed to update event config." }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            financeRepo.exportSignedBackup()
                .onSuccess { jsonStr ->
                    runCatching {
                        appContext.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(jsonStr.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Unable to open backup destination.")
                    }.onSuccess {
                        bannerMessageState.value = "Signed GatherDesk backup exported."
                    }.onFailure {
                        errorMessageState.value = it.message ?: "Failed to write backup file."
                    }
                }
                .onFailure { errorMessageState.value = it.message ?: "Backup export failed." }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to open backup file.")
                financeRepo.restoreFromBackup(raw).getOrThrow()
            }.onSuccess { (bundle, safetyFile) ->
                safetyBackupsState.value = BackupRestoreService.listSafetyBackups(appContext)
                bannerMessageState.value = "Restored ${bundle.payload.students.size} attendee(s). Safety backup: ${safetyFile.name}"
            }.onFailure {
                errorMessageState.value = it.message ?: "Restore failed."
            }
        }
    }

    private data class CoreBundle(
        val config: EventConfigEntity?,
        val students: List<StudentEntity>,
        val passes: List<PassEntity>,
        val attendance: List<AttendanceRecordEntity>,
        val expenses: List<ExpenseEntity>
    )

    private data class OpsExtraBundle(
        val refunds: List<RefundEntity>,
        val waLogs: List<WhatsAppLogEntity>,
        val imports: List<ImportHistoryEntity>,
        val payments: List<PaymentTransactionEntity>,
        val audits: List<AuditLogEntity>
    )

    private data class EditorMetaBundle(
        val events: List<EventEntity>,
        val historyByEvent: Map<String, PassEditorHistory>,
        val selectedElement: PassElementType?
    )

    private data class TransientBundle(
        val excel: ExcelImportUiState,
        val qr: QrVerificationOutcome?,
        val backups: List<File>,
        val expectedFeePaisa: Long,
        val editorMeta: EditorMetaBundle
    )

    private data class MetaBundle(
        val banner: String?,
        val error: String?,
        val coldStartMs: Long
    )

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            val db = GatherDeskDatabase.getInstance(appCtx)
            val authRepo = AuthAndConfigRepository(appCtx, db)
            val opsRepo = StudentAndOperationsRepository(appCtx, db, authRepo)
            val financeRepo = FinanceAndBackupRepository(appCtx, db, authRepo)
            return GatherDeskViewModel(appCtx, authRepo, opsRepo, financeRepo) as T
        }
    }
}
