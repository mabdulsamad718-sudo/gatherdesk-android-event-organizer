package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.CheckInLockEntity
import com.example.data.local.DefaultEventConstants
import com.example.data.local.DeletedRecordTombstoneEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GatherDeskDatabase
import com.example.data.local.PaymentTransactionEntity
import com.example.data.local.RefundEntity
import com.example.data.local.StudentContactEntity
import com.example.data.local.StudentEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.model.AppModule
import com.example.data.model.AttendanceStatus
import com.example.data.model.PassStatus
import com.example.data.model.PaymentMode
import com.example.service.BackupBundle
import com.example.service.BackupPayload
import com.example.service.BackupRestoreService
import com.example.service.BackupValidationResult
import com.example.service.CurrencyUtils
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID
import kotlin.math.abs

data class FinancialSummary(
    val totalCollectedPaisa: Long,
    val cashCollectedPaisa: Long,
    val onlineCollectedPaisa: Long,
    val presentCollectedPaisa: Long,
    val absentCollectedPaisa: Long,
    val totalExpensesPaisa: Long,
    val totalRefundsPaisa: Long,
    val netRemainingBalancePaisa: Long
)

class FinanceAndBackupRepository(
    private val context: Context,
    private val db: GatherDeskDatabase,
    private val authRepo: AuthAndConfigRepository
) {
    val expensesFlow: Flow<List<ExpenseEntity>> = db.expenseDao().observeAll()
    val refundsFlow: Flow<List<RefundEntity>> = db.refundDao().observeAll()
    val paymentsFlow: Flow<List<PaymentTransactionEntity>> = db.paymentDao().observeAll()

    fun computeFinancialSummary(
        students: List<StudentEntity>,
        expenses: List<ExpenseEntity>,
        refunds: List<RefundEntity>,
        payments: List<PaymentTransactionEntity> = emptyList()
    ): FinancialSummary {
        var totalCollected = 0L
        var cashCollected = 0L
        var onlineCollected = 0L
        var presentCollected = 0L
        var absentCollected = 0L

        val paymentsByStudent = if (payments.isNotEmpty()) payments.groupBy { it.studentId } else emptyMap()

        for (student in students) {
            val stuPayments = paymentsByStudent[student.id]
            val stTotal: Long
            val stCash: Long
            val stOnline: Long
            if (!stuPayments.isNullOrEmpty()) {
                stTotal = stuPayments.sumOf { it.amountPaisa }.coerceAtLeast(0L)
                stCash = stuPayments.sumOf { it.cashAmountPaisa }.coerceAtLeast(0L)
                stOnline = stuPayments.sumOf { it.onlineAmountPaisa }.coerceAtLeast(0L)
            } else {
                stTotal = student.amountPaidPaisa
                stCash = student.cashAmountPaisa
                stOnline = student.onlineAmountPaisa
            }
            totalCollected += stTotal
            cashCollected += stCash
            onlineCollected += stOnline
            if (student.attendanceStatus == AttendanceStatus.PRESENT.name) {
                presentCollected += stTotal
            } else {
                absentCollected += stTotal
            }
        }

        val totalExpenses = expenses.sumOf { it.amountPaisa }
        val totalRefunds = refunds.sumOf { it.amountPaisa }
        val netRemaining = totalCollected - totalExpenses - totalRefunds

        return FinancialSummary(
            totalCollectedPaisa = totalCollected,
            cashCollectedPaisa = cashCollected,
            onlineCollectedPaisa = onlineCollected,
            presentCollectedPaisa = presentCollected,
            absentCollectedPaisa = absentCollected,
            totalExpensesPaisa = totalExpenses,
            totalRefundsPaisa = totalRefunds,
            netRemainingBalancePaisa = netRemaining
        )
    }

    suspend fun recordPaymentTransaction(
        studentId: String,
        paymentMode: PaymentMode,
        amountPaisa: Long,
        cashAmountPaisa: Long,
        onlineAmountPaisa: Long,
        paymentDate: String,
        transactionRef: String,
        isReversal: Boolean = false,
        reversesPaymentId: String? = null,
        reasonNote: String = ""
    ): Result<PaymentTransactionEntity> = runCatching {
        val config = db.eventConfigDao().getConfig()
        val currencyCode = config?.currencyCode ?: CurrencyUtils.DEFAULT_CURRENCY_CODE
        val zeroDisplay = CurrencyUtils.formatMinorUnits(0L, currencyCode)
        require(amountPaisa > 0L) { "Payment amount must be greater than $zeroDisplay." }
        val student = db.studentDao().getById(studentId)
            ?: throw IllegalArgumentException("Attendee not found.")

        val (absCash, absOnline) = when (paymentMode) {
            PaymentMode.CASH -> amountPaisa to 0L
            PaymentMode.ONLINE -> 0L to amountPaisa
            PaymentMode.CASH_ONLINE -> {
                require(abs(cashAmountPaisa) + abs(onlineAmountPaisa) == amountPaisa) {
                    "Cash + Online split must equal payment amount."
                }
                abs(cashAmountPaisa) to abs(onlineAmountPaisa)
            }
        }
        val sign = if (isReversal) -1L else 1L
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val tx = PaymentTransactionEntity(
            id = UUID.randomUUID().toString(),
            eventId = student.eventId,
            studentId = student.id,
            paymentMode = paymentMode.name,
            amountPaisa = sign * amountPaisa,
            cashAmountPaisa = sign * absCash,
            onlineAmountPaisa = sign * absOnline,
            transactionRef = transactionRef.trim(),
            paymentDate = paymentDate.trim(),
            recordedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
            recordedByName = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            isReversal = isReversal,
            reversesPaymentId = reversesPaymentId,
            reasonNote = reasonNote.trim().ifBlank { if (isReversal) "Payment reversal" else "Additional payment" },
            idempotencyKey = "pay_tx_${student.id}_${UUID.randomUUID().toString().take(12)}",
            deviceId = deviceId,
            serverVersion = 1L,
            syncStatus = "LOCAL",
            createdAt = now
        )

        db.withTransaction {
            db.paymentDao().insertIgnore(tx)
            val allForStudent = db.paymentDao().getForStudent(student.id)
            val newTotal = allForStudent.sumOf { it.amountPaisa }.coerceAtLeast(0L)
            val newCash = allForStudent.sumOf { it.cashAmountPaisa }.coerceAtLeast(0L)
            val newOnline = allForStudent.sumOf { it.onlineAmountPaisa }.coerceAtLeast(0L)
            val newMode = when {
                newCash > 0L && newOnline > 0L -> PaymentMode.CASH_ONLINE.name
                newOnline > 0L -> PaymentMode.ONLINE.name
                else -> PaymentMode.CASH.name
            }
            val updatedStudent = student.copy(
                amountPaidPaisa = newTotal,
                cashAmountPaisa = newCash,
                onlineAmountPaisa = newOnline,
                paymentMode = newMode,
                paymentDate = paymentDate.trim().ifBlank { student.paymentDate },
                transactionRef = transactionRef.trim().ifBlank { student.transactionRef },
                updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                updatedAt = now,
                deviceId = deviceId,
                serverVersion = student.serverVersion + 1L,
                syncStatus = "LOCAL"
            )
            db.studentDao().update(updatedStudent)

            val audit = authRepo.buildAuditEntity(
                action = if (isReversal) "PAYMENT_REVERSED" else "PAYMENT_RECORDED",
                module = AppModule.FINANCIAL,
                targetId = tx.id,
                details = "${student.fullName}: ${if (isReversal) "-" else "+"}${CurrencyUtils.formatMinorUnits(amountPaisa, currencyCode)} (${tx.reasonNote})",
                deviceId = deviceId,
                timestamp = now,
                eventId = student.eventId
            )
            db.auditLogDao().insert(audit)
        }
        tx
    }

    suspend fun saveExpense(
        existingId: String?,
        title: String,
        category: String,
        amountPaisa: Long,
        expenseDate: String,
        notes: String
    ): Result<ExpenseEntity> = runCatching {
        val config = db.eventConfigDao().getConfig()
        val currencyCode = config?.currencyCode ?: CurrencyUtils.DEFAULT_CURRENCY_CODE
        val zeroDisplay = CurrencyUtils.formatMinorUnits(0L, currencyCode)
        val cleanTitle = title.trim()
        require(cleanTitle.isNotBlank()) { "Expense title is required." }
        require(amountPaisa > 0L) { "Expense amount must be greater than $zeroDisplay." }
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val eventId = config?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
            ?: DefaultEventConstants.DEFAULT_EVENT_UUID
        val existing = existingId?.let { id -> db.expenseDao().getAll().firstOrNull { it.id == id } }
        val entity = ExpenseEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            title = cleanTitle,
            category = category.trim().ifBlank { "General" },
            amountPaisa = amountPaisa,
            expenseDate = expenseDate.trim(),
            notes = notes.trim(),
            recordedBy = existing?.recordedBy ?: AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            eventId = existing?.eventId ?: eventId,
            deviceId = deviceId,
            serverVersion = (existing?.serverVersion ?: 0L) + 1L,
            syncStatus = "LOCAL",
            deletedAt = null
        )
        val audit = authRepo.buildAuditEntity(
            action = if (existing == null) "EXPENSE_RECORDED" else "EXPENSE_UPDATED",
            module = AppModule.FINANCIAL,
            targetId = entity.id,
            details = "${entity.title} (${entity.category}) - ${CurrencyUtils.formatMinorUnits(entity.amountPaisa, currencyCode)}",
            deviceId = deviceId,
            timestamp = now,
            eventId = entity.eventId
        )

        db.withTransaction {
            db.expenseDao().upsert(entity)
            db.auditLogDao().insert(audit)
        }
        entity
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> = runCatching {
        val existing = db.expenseDao().getByIdIncludingDeleted(expenseId) ?: return@runCatching
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val audit = authRepo.buildAuditEntity(
            action = "EXPENSE_DELETED",
            module = AppModule.FINANCIAL,
            targetId = expenseId,
            details = "Soft-deleted expense ${existing.title} ($expenseId)",
            deviceId = deviceId,
            timestamp = now,
            eventId = existing.eventId
        )

        db.withTransaction {
            db.expenseDao().softDeleteById(expenseId, now, "LOCAL")
            db.deletedRecordDao().upsert(
                DeletedRecordTombstoneEntity(
                    id = "del_exp_${existing.id}",
                    eventId = existing.eventId,
                    entityType = "EXPENSE",
                    recordId = existing.id,
                    deletedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    deviceId = deviceId,
                    deletedAt = now
                )
            )
            db.auditLogDao().insert(audit)
        }
    }

    suspend fun issueRefund(
        studentId: String,
        amountPaisa: Long,
        reason: String,
        refundDate: String,
        revokeActivePass: Boolean
    ): Result<RefundEntity> = runCatching {
        val config = db.eventConfigDao().getConfig()
        val currencyCode = config?.currencyCode ?: CurrencyUtils.DEFAULT_CURRENCY_CODE
        val zeroDisplay = CurrencyUtils.formatMinorUnits(0L, currencyCode)
        val student = db.studentDao().getById(studentId)
            ?: throw IllegalArgumentException("Attendee not found.")
        require(amountPaisa > 0L) { "Refund amount must be greater than $zeroDisplay." }
        require(amountPaisa <= student.amountPaidPaisa) {
            "Refund cannot exceed attendee's paid amount (${CurrencyUtils.formatMinorUnits(student.amountPaidPaisa, currencyCode)})."
        }
        val cleanReason = reason.trim()
        require(cleanReason.isNotBlank()) { "Refund reason is required." }

        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val refund = RefundEntity(
            id = UUID.randomUUID().toString(),
            studentId = student.id,
            studentNameSnapshot = student.fullName,
            amountPaisa = amountPaisa,
            reason = cleanReason,
            refundDate = refundDate.trim(),
            authorizedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            createdAt = now,
            eventId = student.eventId,
            deviceId = deviceId,
            serverVersion = 1L,
            syncStatus = "LOCAL"
        )
        val activePass = if (revokeActivePass) db.passDao().getActiveForStudent(student.id) else null
        val updatedPass = activePass?.copy(
            status = PassStatus.REVOKED.name,
            revokedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            revokedAt = now,
            revokeReason = "Revoked due to refund: $cleanReason",
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = activePass.serverVersion + 1L,
            syncStatus = "LOCAL"
        )
        val updatedStudent = if (revokeActivePass) {
            student.copy(
                passStatus = PassStatus.REVOKED.name,
                updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                updatedAt = now,
                deviceId = deviceId,
                serverVersion = student.serverVersion + 1L,
                syncStatus = "LOCAL"
            )
        } else {
            null
        }
        val audit = authRepo.buildAuditEntity(
            action = "REFUND_ISSUED",
            module = AppModule.FINANCIAL,
            targetId = refund.id,
            details = "Refunded ${CurrencyUtils.formatMinorUnits(amountPaisa, currencyCode)} to ${student.fullName} (revokePass=$revokeActivePass)",
            deviceId = deviceId,
            timestamp = now,
            eventId = student.eventId
        )

        db.withTransaction {
            db.refundDao().insert(refund)
            if (revokeActivePass) {
                if (updatedPass != null) {
                    db.passDao().upsert(updatedPass)
                }
                updatedStudent?.let { st ->
                    db.studentDao().update(st)
                }
            }
            db.auditLogDao().insert(audit)
        }
        refund
    }

    suspend fun capturePayloadSnapshot(): BackupPayload {
        return BackupPayload(
            organizers = emptyList(),
            authorizedDevices = emptyList(),
            eventConfig = db.eventConfigDao().getConfig(),
            students = db.studentDao().getAllIncludingDeleted(),
            passes = db.passDao().getAll(),
            attendanceRecords = db.attendanceDao().getAll(),
            expenses = db.expenseDao().getAll(),
            refunds = db.refundDao().getAll(),
            whatsAppLogs = db.whatsAppLogDao().getAll(),
            importHistory = db.importHistoryDao().getAll(),
            auditLogs = db.auditLogDao().getAll(),
            events = db.eventDao().getAll(),
            studentContacts = db.studentContactDao().getAll(),
            payments = db.paymentDao().getAll(),
            deletedRecords = db.deletedRecordDao().getAll(),
            syncConflicts = emptyList()
        )
    }

    suspend fun exportSignedBackup(): Result<String> = runCatching {
        val payload = capturePayloadSnapshot()
        val jsonStr = BackupRestoreService.buildSignedBackupJson(payload, AuthAndConfigRepository.LOCAL_ACTOR_NAME)
        authRepo.logAudit(
            action = "BACKUP_EXPORTED",
            module = AppModule.SETTINGS,
            targetId = "backup_snapshot",
            details = "Exported ${payload.students.size} attendees, ${payload.payments.size} payments, ${payload.passes.size} passes, ${payload.expenses.size} expenses"
        )
        jsonStr
    }

    fun inspectBackup(rawJson: String): BackupValidationResult {
        return BackupRestoreService.validateBackupJson(rawJson)
    }

    suspend fun restoreFromBackup(
        rawJson: String
    ): Result<Pair<BackupBundle, File>> = runCatching {
        val validation = BackupRestoreService.validateBackupJson(rawJson)
        val bundle = when (validation) {
            is BackupValidationResult.Valid -> validation.bundle
            is BackupValidationResult.Invalid -> throw IllegalArgumentException(validation.reason)
        }

        val currentPayload = capturePayloadSnapshot()
        val safetyFile = BackupRestoreService.writeSafetyBackupFile(context, currentPayload, AuthAndConfigRepository.LOCAL_ACTOR_NAME)

        val p = bundle.payload
        val restoredEventUuid = p.eventConfig?.eventUuid?.ifBlank {
            p.events.firstOrNull { it.isActive }?.id ?: p.events.firstOrNull()?.id ?: DefaultEventConstants.DEFAULT_EVENT_UUID
        } ?: p.events.firstOrNull { it.isActive }?.id ?: p.events.firstOrNull()?.id ?: DefaultEventConstants.DEFAULT_EVENT_UUID

        db.withTransaction {
            db.syncConflictDao().deleteAll()
            db.deletedRecordDao().deleteAll()
            db.paymentDao().deleteAllForRestoreOnly()
            db.studentContactDao().deleteAll()
            db.checkInLockDao().deleteAll()
            db.attendanceDao().deleteAll()
            db.whatsAppLogDao().deleteAll()
            db.refundDao().deleteAll()
            db.passDao().deleteAll()
            db.studentDao().deleteAll()
            db.expenseDao().deleteAll()
            db.importHistoryDao().deleteAll()
            db.authorizedDeviceDao().deleteAll()
            db.eventDao().deleteAll()
            db.organizerDao().deleteAll()
            db.auditLogDao().deleteAll()

            p.events.forEach { db.eventDao().upsert(it) }
            p.eventConfig?.let { db.eventConfigDao().upsert(it) }
            if (p.events.isNotEmpty()) {
                db.eventDao().setActiveEvent(restoredEventUuid)
            }
            val meta = db.syncMetadataDao().get() ?: SyncMetadataEntity()
            db.syncMetadataDao().upsert(meta.copy(activeEventId = restoredEventUuid))

            if (p.students.isNotEmpty()) db.studentDao().insertAll(p.students)
            if (p.studentContacts.isNotEmpty()) {
                db.studentContactDao().upsertAll(p.studentContacts)
            } else if (p.students.isNotEmpty()) {
                db.studentContactDao().upsertAll(
                    p.students.filter { it.normalizedWhatsapp.isNotBlank() }.map { st ->
                        StudentContactEntity(
                            id = "contact_${st.id}",
                            studentId = st.id,
                            eventId = st.eventId,
                            whatsappNumber = st.whatsappNumber,
                            normalizedWhatsapp = st.normalizedWhatsapp,
                            isPrimary = true,
                            createdAt = st.createdAt,
                            updatedAt = st.updatedAt,
                            deviceId = st.deviceId,
                            serverVersion = 1L,
                            syncStatus = "LOCAL"
                        )
                    }
                )
            }
            if (p.payments.isNotEmpty()) {
                db.paymentDao().insertAllIgnore(p.payments)
            } else if (p.students.isNotEmpty()) {
                db.paymentDao().insertAllIgnore(
                    p.students.filter { it.amountPaidPaisa > 0L && it.deletedAt == null }.map { st ->
                        PaymentTransactionEntity(
                            id = "pay_restored_${st.id}",
                            eventId = st.eventId,
                            studentId = st.id,
                            paymentMode = st.paymentMode,
                            amountPaisa = st.amountPaidPaisa,
                            cashAmountPaisa = st.cashAmountPaisa,
                            onlineAmountPaisa = st.onlineAmountPaisa,
                            transactionRef = st.transactionRef,
                            paymentDate = st.paymentDate,
                            recordedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
                            recordedByName = st.createdBy.ifBlank { AuthAndConfigRepository.LOCAL_ACTOR_NAME },
                            isReversal = false,
                            reversesPaymentId = null,
                            reasonNote = "Restored backup initial payment",
                            idempotencyKey = "pay_restored_${st.id}",
                            deviceId = st.deviceId,
                            serverVersion = 1L,
                            syncStatus = "LOCAL",
                            createdAt = st.createdAt
                        )
                    }
                )
            }
            if (p.passes.isNotEmpty()) db.passDao().upsertAll(p.passes)
            if (p.attendanceRecords.isNotEmpty()) db.attendanceDao().insertAll(p.attendanceRecords)
            if (p.expenses.isNotEmpty()) db.expenseDao().insertAll(p.expenses)
            if (p.refunds.isNotEmpty()) db.refundDao().insertAll(p.refunds)
            if (p.whatsAppLogs.isNotEmpty()) db.whatsAppLogDao().upsertAll(p.whatsAppLogs)
            if (p.importHistory.isNotEmpty()) db.importHistoryDao().insertAll(p.importHistory)
            if (p.auditLogs.isNotEmpty()) db.auditLogDao().insertAll(p.auditLogs)
            if (p.deletedRecords.isNotEmpty()) db.deletedRecordDao().upsertAll(p.deletedRecords)

            val activePassesByStudent = p.passes.filter { it.status == PassStatus.ACTIVE.name }.associateBy { it.studentId }
            val fallbackEventKey = p.eventConfig?.eventIdKey?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY }
                ?: DefaultEventConstants.DEFAULT_EVENT_KEY
            p.students.filter { it.attendanceStatus == AttendanceStatus.PRESENT.name && it.deletedAt == null }.forEach { st ->
                val pass = activePassesByStudent[st.id]
                if (pass != null) {
                    db.checkInLockDao().insertIgnore(
                        CheckInLockEntity(
                            passId = pass.id,
                            studentId = st.id,
                            passCode = pass.passCode,
                            eventIdKey = pass.eventIdKey.ifBlank { fallbackEventKey },
                            terminalId = AuthAndConfigRepository.LOCAL_TERMINAL_LABEL,
                            checkedInBy = st.updatedBy.ifBlank { AuthAndConfigRepository.LOCAL_ACTOR_NAME },
                            checkedInAt = st.checkInTimestamp ?: st.updatedAt,
                            status = "CHECKED_IN"
                        )
                    )
                }
            }
        }

        authRepo.logAudit(
            action = "BACKUP_RESTORED",
            module = AppModule.SETTINGS,
            targetId = bundle.sha256Checksum.take(16),
            details = "Restored backup from ${bundle.exportedBy}; safety backup saved at ${safetyFile.name}"
        )
        bundle to safetyFile
    }
}
