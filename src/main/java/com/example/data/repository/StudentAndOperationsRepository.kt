package com.example.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AttendanceRecordEntity
import com.example.data.local.CheckInLockEntity
import com.example.data.local.DefaultEventConstants
import com.example.data.local.DeletedRecordTombstoneEntity
import com.example.data.local.EventConfigEntity
import com.example.data.local.GatherDeskDatabase
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.PassEntity
import com.example.data.local.PaymentTransactionEntity
import com.example.data.local.StudentContactEntity
import com.example.data.local.StudentEntity
import com.example.data.local.WhatsAppLogEntity
import com.example.data.model.AppModule
import com.example.data.model.AttendanceStatus
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.CheckInMethod
import com.example.data.model.FieldRequirement
import com.example.data.model.Gender
import com.example.data.model.PassStatus
import com.example.data.model.PassVariant
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import com.example.data.model.WhatsAppDeliveryStatus
import com.example.data.model.WhatsAppTemplateType
import com.example.security.SecurityUtils
import com.example.service.CurrencyUtils
import com.example.service.DateTimeUtils
import com.example.service.PhoneNormalizer
import com.example.service.ValidStudentImportRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

sealed class QrVerificationOutcome {
    data class ValidCheckIn(
        val student: StudentEntity,
        val pass: PassEntity,
        val record: AttendanceRecordEntity,
        val verifiedGlobally: Boolean
    ) : QrVerificationOutcome()

    data class AlreadyCheckedIn(
        val student: StudentEntity,
        val pass: PassEntity,
        val previousCheckInAt: Long?,
        val terminalLabel: String? = null,
        val verifiedBy: String? = null,
        val isGlobalRemoteLock: Boolean = false
    ) : QrVerificationOutcome()

    data class InvalidQrFormat(val rawCode: String) : QrVerificationOutcome()
    data class PassNotFound(val rawCode: String) : QrVerificationOutcome()
    data class WrongEvent(
        val student: StudentEntity?,
        val pass: PassEntity,
        val expectedEventKey: String,
        val actualEventKey: String
    ) : QrVerificationOutcome()

    data class CancelledOrRevoked(
        val student: StudentEntity?,
        val pass: PassEntity,
        val isSuperseded: Boolean = false
    ) : QrVerificationOutcome()

    data class VerificationUnavailable(val reason: String) : QrVerificationOutcome()
}

data class StudentDraft(
    val existingId: String? = null,
    val fullName: String,
    val whatsappNumber: String = "",
    val department: String = "",
    val section: String = "",
    val semester: Semester = Semester.GENERAL,
    val gender: Gender = Gender.UNSPECIFIED,
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val totalAmountPaisa: Long = 0L,
    val cashAmountPaisa: Long = 0L,
    val onlineAmountPaisa: Long = 0L,
    val paymentDate: String = "",
    val transactionRef: String = "",
    val photoSourceUri: String? = null,
    val email: String = "",
    val organization: String = "",
    val registrationNumber: String = "",
    val roleOrGroup: String = "",
    val customFieldsJson: String = "{}"
)

class StudentAndOperationsRepository(
    private val context: Context,
    private val db: GatherDeskDatabase,
    private val authRepo: AuthAndConfigRepository
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val studentsFlow: Flow<List<StudentEntity>> = db.studentDao().observeAll()
    val passesFlow: Flow<List<PassEntity>> = db.passDao().observeAll()
    val attendanceFlow: Flow<List<AttendanceRecordEntity>> = db.attendanceDao().observeAll()
    val whatsAppLogsFlow: Flow<List<WhatsAppLogEntity>> = db.whatsAppLogDao().observeAll()
    val importHistoryFlow: Flow<List<ImportHistoryEntity>> = db.importHistoryDao().observeAll()

    suspend fun saveStudent(draft: StudentDraft): Result<StudentEntity> = runCatching {
        val cleanName = draft.fullName.trim()
        require(cleanName.isNotBlank()) { "Attendee full name is required." }

        val config = db.eventConfigDao().getConfig()
        val eventId = config?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
            ?: DefaultEventConstants.DEFAULT_EVENT_UUID
        val currencyCode = config?.currencyCode ?: CurrencyUtils.DEFAULT_CURRENCY_CODE
        val fieldPolicy = AttendeeFieldPolicy.fromJson(config?.attendeeFieldPolicyJson)
        val defaultCc = config?.waCountryCode?.ifBlank { "+1" } ?: "+1"

        val cleanEmail = draft.email.trim()
        if (fieldPolicy.email == FieldRequirement.REQUIRED && cleanEmail.isBlank()) {
            throw IllegalArgumentException("Email address is required by this event's registration policy.")
        }
        if (cleanEmail.isNotBlank() && (!cleanEmail.contains("@") || !cleanEmail.contains("."))) {
            throw IllegalArgumentException("Enter a valid email address.")
        }

        val normalizedWa = if (draft.whatsappNumber.isBlank()) {
            if (fieldPolicy.phone == FieldRequirement.REQUIRED) {
                throw IllegalArgumentException("Phone number is required by this event's registration policy.")
            }
            ""
        } else {
            PhoneNormalizer.normalize(draft.whatsappNumber, defaultCc)
                ?: throw IllegalArgumentException("Enter a valid international phone number (e.g., $defaultCc 555 0100).")
        }

        if (normalizedWa.isNotBlank()) {
            val existingByWa = db.studentDao().getByNormalizedWhatsapp(normalizedWa)
            if (existingByWa != null && existingByWa.id != draft.existingId && existingByWa.eventId == eventId) {
                throw IllegalStateException("Duplicate phone number: already registered to ${existingByWa.fullName}.")
            }
        }

        val cleanOrg = draft.organization.trim()
        if (fieldPolicy.organization == FieldRequirement.REQUIRED && cleanOrg.isBlank()) {
            throw IllegalArgumentException("Organization is required by this event's registration policy.")
        }
        val cleanDept = draft.department.trim()
        if (fieldPolicy.roleOrDepartment == FieldRequirement.REQUIRED && cleanDept.isBlank()) {
            throw IllegalArgumentException("Role / Department is required by this event's registration policy.")
        }
        val cleanRegNo = draft.registrationNumber.trim()
        if (fieldPolicy.registrationNumber == FieldRequirement.REQUIRED && cleanRegNo.isBlank()) {
            throw IllegalArgumentException("Registration number is required by this event's registration policy.")
        }
        if (fieldPolicy.gender == FieldRequirement.REQUIRED && draft.gender == Gender.UNSPECIFIED) {
            throw IllegalArgumentException("Gender selection is required by this event's registration policy.")
        }

        require(draft.totalAmountPaisa >= 0L) { "Registration fee amount cannot be negative." }
        if (fieldPolicy.payment == FieldRequirement.REQUIRED && !(config?.isFreeEvent ?: true) && draft.totalAmountPaisa <= 0L) {
            throw IllegalArgumentException("Paid amount must be greater than ${CurrencyUtils.formatMinorUnits(0L, currencyCode)}.")
        }

        val (cashPaisa, onlinePaisa) = when (draft.paymentMode) {
            PaymentMode.CASH -> draft.totalAmountPaisa to 0L
            PaymentMode.ONLINE -> 0L to draft.totalAmountPaisa
            PaymentMode.CASH_ONLINE -> {
                if (draft.totalAmountPaisa == 0L) {
                    0L to 0L
                } else {
                    require(draft.cashAmountPaisa + draft.onlineAmountPaisa == draft.totalAmountPaisa) {
                        "Cash + Online split must equal total paid amount."
                    }
                    draft.cashAmountPaisa to draft.onlineAmountPaisa
                }
            }
        }

        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val existing = draft.existingId?.let { db.studentDao().getById(it) }
        val studentId = existing?.id ?: UUID.randomUUID().toString()
        val storedPhoto = resolveAndCopyPhotoUri(draft.photoSourceUri, studentId, existing?.photoUri)

        val deltaTotal = if (existing == null) draft.totalAmountPaisa else draft.totalAmountPaisa - existing.amountPaidPaisa
        val deltaCash = if (existing == null) cashPaisa else cashPaisa - existing.cashAmountPaisa
        val deltaOnline = if (existing == null) onlinePaisa else onlinePaisa - existing.onlineAmountPaisa

        val nextVersion = (existing?.serverVersion ?: 0L) + 1L
        val formattedPhone = if (normalizedWa.isNotBlank()) PhoneNormalizer.formatDisplay(normalizedWa) else ""
        val entity = StudentEntity(
            id = studentId,
            fullName = cleanName,
            photoUri = storedPhoto,
            whatsappNumber = formattedPhone,
            normalizedWhatsapp = normalizedWa,
            department = cleanDept,
            section = draft.section.trim(),
            semester = draft.semester.name,
            gender = draft.gender.name,
            amountPaidPaisa = draft.totalAmountPaisa,
            cashAmountPaisa = cashPaisa,
            onlineAmountPaisa = onlinePaisa,
            paymentMode = draft.paymentMode.name,
            paymentDate = draft.paymentDate.trim(),
            transactionRef = draft.transactionRef.trim(),
            passStatus = existing?.passStatus ?: PassStatus.UNISSUED.name,
            attendanceStatus = existing?.attendanceStatus ?: AttendanceStatus.PENDING.name,
            checkInMethod = existing?.checkInMethod ?: CheckInMethod.NONE.name,
            checkInTimestamp = existing?.checkInTimestamp,
            createdBy = existing?.createdBy ?: AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            eventId = existing?.eventId ?: eventId,
            deviceId = deviceId,
            serverVersion = nextVersion,
            syncStatus = "LOCAL",
            deletedAt = null,
            email = cleanEmail,
            organization = cleanOrg,
            registrationNumber = cleanRegNo,
            roleOrGroup = draft.roleOrGroup.trim(),
            customFieldsJson = draft.customFieldsJson.ifBlank { "{}" }
        )

        val contact = if (normalizedWa.isNotBlank()) {
            StudentContactEntity(
                id = "contact_${entity.id}",
                studentId = entity.id,
                eventId = entity.eventId,
                whatsappNumber = entity.whatsappNumber,
                normalizedWhatsapp = entity.normalizedWhatsapp,
                isPrimary = true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deviceId = deviceId,
                serverVersion = nextVersion,
                syncStatus = "LOCAL"
            )
        } else null

        val shouldInsertPayment = if (existing == null) {
            draft.totalAmountPaisa > 0L
        } else {
            deltaTotal != 0L || deltaCash != 0L || deltaOnline != 0L
        }

        val paymentTx = if (shouldInsertPayment) {
            val isRev = existing != null && deltaTotal < 0L
            PaymentTransactionEntity(
                id = UUID.randomUUID().toString(),
                eventId = entity.eventId,
                studentId = entity.id,
                paymentMode = draft.paymentMode.name,
                amountPaisa = deltaTotal,
                cashAmountPaisa = deltaCash,
                onlineAmountPaisa = deltaOnline,
                transactionRef = draft.transactionRef.trim(),
                paymentDate = draft.paymentDate.trim(),
                recordedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
                recordedByName = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                isReversal = isRev,
                reversesPaymentId = null,
                reasonNote = when {
                    existing == null -> "Initial registration payment"
                    isRev -> "Payment adjustment"
                    else -> "Additional registration payment"
                },
                idempotencyKey = if (existing == null) "pay_init_${entity.id}" else "pay_adj_${entity.id}_${UUID.randomUUID().toString().take(8)}",
                deviceId = deviceId,
                serverVersion = 1L,
                syncStatus = "LOCAL",
                createdAt = now
            )
        } else null

        val formattedAmt = if (entity.amountPaidPaisa > 0L) {
            CurrencyUtils.formatMinorUnits(entity.amountPaidPaisa, currencyCode)
        } else {
            "Free / Complimentary"
        }
        val audit = authRepo.buildAuditEntity(
            action = if (existing == null) "ATTENDEE_CREATED" else "ATTENDEE_UPDATED",
            module = AppModule.STUDENTS,
            targetId = entity.id,
            details = "${entity.fullName} ($formattedAmt)",
            deviceId = deviceId,
            timestamp = now,
            eventId = entity.eventId
        )

        db.withTransaction {
            if (existing == null) db.studentDao().insert(entity) else db.studentDao().update(entity)
            contact?.let { db.studentContactDao().upsert(it) }
            paymentTx?.let { db.paymentDao().insertIgnore(it) }
            db.auditLogDao().insert(audit)
        }
        entity
    }

    private fun resolveAndCopyPhotoUri(sourceUri: String?, studentId: String, previousPath: String?): String? {
        if (sourceUri.isNullOrBlank()) return null
        if (sourceUri == previousPath) return previousPath
        if (sourceUri.startsWith("/") && File(sourceUri).exists()) return sourceUri
        return try {
            val uri = Uri.parse(sourceUri)
            val dir = File(context.filesDir, "attendee_photos").apply { mkdirs() }
            val dest = File(dir, "$studentId.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        } catch (_: Exception) {
            previousPath
        }
    }

    suspend fun deleteStudents(ids: List<String>): Result<Int> = runCatching {
        if (ids.isEmpty()) return@runCatching 0
        val toDelete = ids.mapNotNull { db.studentDao().getById(it) }
        if (toDelete.isEmpty()) return@runCatching 0

        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val activeEventId = toDelete.first().eventId
        val audit = authRepo.buildAuditEntity(
            action = "ATTENDEES_DELETED",
            module = AppModule.STUDENTS,
            targetId = ids.joinToString(",").take(64),
            details = "Soft-deleted ${toDelete.size} attendee record(s)",
            deviceId = deviceId,
            timestamp = now,
            eventId = activeEventId
        )

        db.withTransaction {
            db.studentDao().softDeleteByIds(
                ids = toDelete.map { it.id },
                deletedAt = now,
                updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                syncStatus = "LOCAL"
            )
            toDelete.forEach { st ->
                db.deletedRecordDao().upsert(
                    DeletedRecordTombstoneEntity(
                        id = "del_stu_${st.id}",
                        eventId = st.eventId,
                        entityType = "ATTENDEE",
                        recordId = st.id,
                        deletedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                        deviceId = deviceId,
                        deletedAt = now
                    )
                )
            }
            db.auditLogDao().insert(audit)
        }
        toDelete.size
    }

    suspend fun importValidatedStudents(
        fileName: String,
        totalRows: Int,
        validRows: List<ValidStudentImportRow>,
        invalidCount: Int,
        duplicateCount: Int
    ): Result<Int> = runCatching {
        require(validRows.isNotEmpty()) { "No valid rows to import." }

        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val config = db.eventConfigDao().getConfig()
        val eventId = config?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
            ?: DefaultEventConstants.DEFAULT_EVENT_UUID

        val entities = validRows.map { row ->
            val formattedPhone = if (row.normalizedWhatsapp.isNotBlank()) {
                PhoneNormalizer.formatDisplay(row.normalizedWhatsapp)
            } else {
                ""
            }
            StudentEntity(
                id = UUID.randomUUID().toString(),
                fullName = row.fullName,
                photoUri = null,
                whatsappNumber = formattedPhone,
                normalizedWhatsapp = row.normalizedWhatsapp,
                department = row.department,
                section = row.section,
                semester = row.semester.name,
                gender = row.gender.name,
                amountPaidPaisa = row.amountPaidPaisa,
                cashAmountPaisa = row.cashAmountPaisa,
                onlineAmountPaisa = row.onlineAmountPaisa,
                paymentMode = row.paymentMode.name,
                paymentDate = row.paymentDate,
                transactionRef = row.transactionRef,
                passStatus = PassStatus.UNISSUED.name,
                attendanceStatus = AttendanceStatus.PENDING.name,
                checkInMethod = CheckInMethod.NONE.name,
                checkInTimestamp = null,
                createdBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                createdAt = now,
                updatedAt = now,
                eventId = eventId,
                deviceId = deviceId,
                serverVersion = 1L,
                syncStatus = "LOCAL",
                deletedAt = null,
                email = row.email,
                organization = row.organization,
                registrationNumber = row.registrationNumber,
                roleOrGroup = row.roleOrGroup,
                customFieldsJson = "{}"
            )
        }

        val contacts = entities.filter { it.normalizedWhatsapp.isNotBlank() }.map { st ->
            StudentContactEntity(
                id = "contact_${st.id}",
                studentId = st.id,
                eventId = eventId,
                whatsappNumber = st.whatsappNumber,
                normalizedWhatsapp = st.normalizedWhatsapp,
                isPrimary = true,
                createdAt = now,
                updatedAt = now,
                deviceId = deviceId,
                serverVersion = 1L,
                syncStatus = "LOCAL"
            )
        }

        val payments = entities.filter { it.amountPaidPaisa > 0L }.map { st ->
            PaymentTransactionEntity(
                id = UUID.randomUUID().toString(),
                eventId = eventId,
                studentId = st.id,
                paymentMode = st.paymentMode,
                amountPaisa = st.amountPaidPaisa,
                cashAmountPaisa = st.cashAmountPaisa,
                onlineAmountPaisa = st.onlineAmountPaisa,
                transactionRef = st.transactionRef,
                paymentDate = st.paymentDate,
                recordedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
                recordedByName = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                isReversal = false,
                reversesPaymentId = null,
                reasonNote = "Spreadsheet import ($fileName)",
                idempotencyKey = "pay_init_${st.id}",
                deviceId = deviceId,
                serverVersion = 1L,
                syncStatus = "LOCAL",
                createdAt = now
            )
        }

        val audit = authRepo.buildAuditEntity(
            action = "SPREADSHEET_IMPORT_COMMITTED",
            module = AppModule.EXCEL_IMPORT,
            targetId = fileName,
            details = "Imported ${entities.size} attendees from '$fileName' ($invalidCount invalid, $duplicateCount duplicate skipped)",
            deviceId = deviceId,
            timestamp = now,
            eventId = eventId
        )

        db.withTransaction {
            db.studentDao().insertAll(entities)
            if (contacts.isNotEmpty()) db.studentContactDao().upsertAll(contacts)
            if (payments.isNotEmpty()) db.paymentDao().insertAllIgnore(payments)
            val summaryMap = mapOf(
                "fileName" to fileName,
                "imported" to entities.size.toString(),
                "invalid" to invalidCount.toString(),
                "duplicates" to duplicateCount.toString()
            )
            db.importHistoryDao().insert(
                ImportHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    fileName = fileName,
                    totalRows = totalRows,
                    validRows = entities.size,
                    invalidRows = invalidCount,
                    duplicateRows = duplicateCount,
                    importedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    summaryJson = json.encodeToString(summaryMap),
                    timestamp = now,
                    eventId = eventId,
                    deviceId = deviceId
                )
            )
            db.auditLogDao().insert(audit)
        }
        entities.size
    }

    suspend fun generatePassForStudent(
        studentId: String,
        variantOverride: PassVariant? = null,
        allowRegenerate: Boolean = false
    ): Result<PassEntity> = runCatching {
        val student = db.studentDao().getById(studentId)
            ?: throw IllegalArgumentException("Attendee not found.")
        val existingActive = db.passDao().getActiveForStudent(studentId)
        if (existingActive != null && !allowRegenerate) {
            return@runCatching existingActive
        }

        val config = db.eventConfigDao().getConfig()
        val snapshotHash = authRepo.computeConfigSnapshotHash(config)
        val eventIdKey = config?.eventIdKey?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY }
            ?: DefaultEventConstants.DEFAULT_EVENT_KEY
        val eventId = config?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
            ?: student.eventId
        val hmacSecret = SecurityUtils.getOrCreateHmacKey(context)
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val totalPasses = db.passDao().getAll().size
        val passId = UUID.randomUUID().toString()
        val qrToken = SecurityUtils.generateOpaqueQrToken(passId, student.id, snapshotHash, hmacSecret)
        val passCode = SecurityUtils.generatePassCode(totalPasses + 1)
        val resolvedVariant = variantOverride ?: when {
            student.semester == Semester.SEM_5.name -> PassVariant.VIP
            else -> PassVariant.STANDARD
        }

        val newPass = PassEntity(
            id = passId,
            passCode = passCode,
            qrToken = qrToken,
            studentId = student.id,
            variant = resolvedVariant.name,
            status = PassStatus.ACTIVE.name,
            issuedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            issuedAt = now,
            revokedBy = null,
            revokedAt = null,
            revokeReason = null,
            eventSnapshotHash = snapshotHash,
            eventIdKey = eventIdKey,
            eventId = eventId,
            deviceId = deviceId,
            serverVersion = 1L,
            syncStatus = "LOCAL",
            updatedAt = now,
            deletedAt = null
        )

        val updatedStudent = student.copy(
            passStatus = PassStatus.ACTIVE.name,
            updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = student.serverVersion + 1L,
            syncStatus = "LOCAL"
        )

        val audit = authRepo.buildAuditEntity(
            action = if (existingActive != null) "PASS_REGENERATED" else "PASS_GENERATED",
            module = AppModule.PASS_STUDIO,
            targetId = newPass.id,
            details = "${newPass.passCode} (${resolvedVariant.displayName}, $eventIdKey) minted for ${student.fullName}",
            deviceId = deviceId,
            timestamp = now,
            eventId = eventId
        )

        db.withTransaction {
            if (existingActive != null) {
                val superseded = existingActive.copy(
                    status = PassStatus.SUPERSEDED.name,
                    revokedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    revokedAt = now,
                    revokeReason = "Superseded by regenerated pass $passCode",
                    updatedAt = now,
                    deviceId = deviceId,
                    serverVersion = existingActive.serverVersion + 1L,
                    syncStatus = "LOCAL"
                )
                db.passDao().upsert(superseded)
            }
            db.passDao().upsert(newPass)
            db.studentDao().update(updatedStudent)
            db.auditLogDao().insert(audit)
        }
        newPass
    }

    suspend fun generateBulkPasses(
        studentIds: List<String>,
        regenerateExisting: Boolean = false
    ): Result<Int> = runCatching {
        var count = 0
        for (id in studentIds) {
            db.studentDao().getById(id) ?: continue
            val active = db.passDao().getActiveForStudent(id)
            if (active != null && !regenerateExisting) continue
            generatePassForStudent(id, variantOverride = null, allowRegenerate = regenerateExisting).getOrThrow()
            count++
        }
        count
    }

    suspend fun revokePass(passId: String, reason: String): Result<Unit> = runCatching {
        val pass = db.passDao().getById(passId) ?: throw IllegalArgumentException("Pass not found.")
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val updatedPass = pass.copy(
            status = PassStatus.REVOKED.name,
            revokedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            revokedAt = now,
            revokeReason = reason.trim().ifBlank { "Revoked by organizer" },
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = pass.serverVersion + 1L,
            syncStatus = "LOCAL"
        )
        val audit = authRepo.buildAuditEntity(
            action = "PASS_REVOKED",
            module = AppModule.PASS_STUDIO,
            targetId = pass.id,
            details = "Revoked ${pass.passCode}: $reason",
            deviceId = deviceId,
            timestamp = now,
            eventId = pass.eventId
        )

        db.withTransaction {
            db.passDao().upsert(updatedPass)
            val student = db.studentDao().getById(pass.studentId)
            if (student != null) {
                val anotherActive = db.passDao().getActiveForStudent(student.id)
                if (anotherActive == null) {
                    val updatedStudent = student.copy(
                        passStatus = PassStatus.REVOKED.name,
                        updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                        updatedAt = now,
                        deviceId = deviceId,
                        serverVersion = student.serverVersion + 1L,
                        syncStatus = "LOCAL"
                    )
                    db.studentDao().update(updatedStudent)
                }
            }
            db.auditLogDao().insert(audit)
        }
    }

    private fun extractCandidateCodeFromUrlOrRaw(cleaned: String): String? {
        if (!cleaned.startsWith("http://", ignoreCase = true) && !cleaned.startsWith("https://", ignoreCase = true)) {
            return null
        }
        return runCatching {
            val uri = Uri.parse(cleaned)
            uri.getQueryParameter("code")?.trim()?.takeIf { it.isNotBlank() }
                ?: uri.getQueryParameter("token")?.trim()?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun verifyAndCheckInQr(rawInput: String): QrVerificationOutcome {
        val cleaned = rawInput.trim()
        val extractedCode = extractCandidateCodeFromUrlOrRaw(cleaned)
        val looksValidToken = cleaned.startsWith("GD.", ignoreCase = true) ||
            cleaned.startsWith("GD-", ignoreCase = true) ||
            cleaned.startsWith("GD26.", ignoreCase = true) ||
            cleaned.startsWith("GD26-", ignoreCase = true) ||
            extractedCode != null ||
            cleaned.length in 6..120
        if (cleaned.isBlank() || !looksValidToken) {
            return QrVerificationOutcome.InvalidQrFormat(cleaned)
        }

        return try {
            val pass = db.passDao().getByQrToken(cleaned)
                ?: db.passDao().getByPassCode(cleaned)
                ?: extractedCode?.let { code ->
                    db.passDao().getByQrToken(code) ?: db.passDao().getByPassCode(code)
                }
                ?: return QrVerificationOutcome.PassNotFound(cleaned)

            val student = db.studentDao().getById(pass.studentId)
                ?: return QrVerificationOutcome.PassNotFound(cleaned)

            when (pass.status) {
                PassStatus.REVOKED.name ->
                    return QrVerificationOutcome.CancelledOrRevoked(student, pass, isSuperseded = false)
                PassStatus.SUPERSEDED.name ->
                    return QrVerificationOutcome.CancelledOrRevoked(student, pass, isSuperseded = true)
                PassStatus.UNISSUED.name ->
                    return QrVerificationOutcome.PassNotFound(cleaned)
            }

            val config = db.eventConfigDao().getConfig()
            val expectedEventKey = config?.eventIdKey?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY }
                ?: DefaultEventConstants.DEFAULT_EVENT_KEY
            if (pass.eventIdKey.isNotBlank() && pass.eventIdKey != expectedEventKey) {
                return QrVerificationOutcome.WrongEvent(
                    student = student,
                    pass = pass,
                    expectedEventKey = expectedEventKey,
                    actualEventKey = pass.eventIdKey
                )
            }

            val localLock = db.checkInLockDao().getByPassId(pass.id)
            if (localLock != null || student.attendanceStatus == AttendanceStatus.PRESENT.name) {
                return QrVerificationOutcome.AlreadyCheckedIn(
                    student = student,
                    pass = pass,
                    previousCheckInAt = localLock?.checkedInAt ?: student.checkInTimestamp,
                    terminalLabel = localLock?.terminalId,
                    verifiedBy = localLock?.checkedInBy,
                    isGlobalRemoteLock = false
                )
            }

            val now = System.currentTimeMillis()
            val deviceId = authRepo.currentDeviceId()
            val idempotencyKey = "qr_checkin_${pass.id}_${UUID.randomUUID().toString().take(12)}"

            val lockEntity = CheckInLockEntity(
                passId = pass.id,
                studentId = student.id,
                passCode = pass.passCode,
                eventIdKey = expectedEventKey,
                terminalId = AuthAndConfigRepository.LOCAL_TERMINAL_LABEL,
                checkedInBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                checkedInAt = now,
                status = "CHECKED_IN"
            )

            db.withTransaction {
                val freshStudent = db.studentDao().getById(student.id)
                    ?: return@withTransaction QrVerificationOutcome.PassNotFound(cleaned)
                val insertedRow = db.checkInLockDao().insertIgnore(lockEntity)
                if (insertedRow == -1L || freshStudent.attendanceStatus == AttendanceStatus.PRESENT.name) {
                    val existingLock = db.checkInLockDao().getByPassId(pass.id)
                    return@withTransaction QrVerificationOutcome.AlreadyCheckedIn(
                        student = freshStudent,
                        pass = pass,
                        previousCheckInAt = existingLock?.checkedInAt ?: freshStudent.checkInTimestamp,
                        terminalLabel = existingLock?.terminalId,
                        verifiedBy = existingLock?.checkedInBy,
                        isGlobalRemoteLock = false
                    )
                }

                val record = AttendanceRecordEntity(
                    id = UUID.randomUUID().toString(),
                    studentId = freshStudent.id,
                    passId = pass.id,
                    status = AttendanceStatus.PRESENT.name,
                    method = CheckInMethod.QR_SCAN.name,
                    scannedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
                    scannedByName = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    terminalLabel = AuthAndConfigRepository.LOCAL_TERMINAL_LABEL,
                    reasonNote = "QR gate verification (${pass.passCode})",
                    isCorrection = false,
                    timestamp = now,
                    eventId = freshStudent.eventId,
                    deviceId = deviceId,
                    idempotencyKey = idempotencyKey,
                    serverVersion = 1L,
                    syncStatus = "LOCAL",
                    hasConflict = false
                )
                db.attendanceDao().insert(record)
                val updatedStudent = freshStudent.copy(
                    attendanceStatus = AttendanceStatus.PRESENT.name,
                    checkInMethod = CheckInMethod.QR_SCAN.name,
                    checkInTimestamp = now,
                    updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    updatedAt = now,
                    deviceId = deviceId,
                    serverVersion = freshStudent.serverVersion + 1L,
                    syncStatus = "LOCAL"
                )
                db.studentDao().update(updatedStudent)

                val audit = authRepo.buildAuditEntity(
                    action = "QR_CHECK_IN",
                    module = AppModule.QR_SCANNER,
                    targetId = freshStudent.id,
                    details = "Checked in ${freshStudent.fullName} via ${pass.passCode}",
                    deviceId = deviceId,
                    timestamp = now,
                    eventId = freshStudent.eventId
                )
                db.auditLogDao().insert(audit)
                QrVerificationOutcome.ValidCheckIn(updatedStudent, pass, record, verifiedGlobally = false)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            QrVerificationOutcome.VerificationUnavailable(e.message ?: "Local verification error.")
        }
    }

    suspend fun manualCheckInOrCorrect(
        studentId: String,
        targetStatus: AttendanceStatus,
        reasonNote: String
    ): Result<Unit> = runCatching {
        val student = db.studentDao().getById(studentId) ?: throw IllegalArgumentException("Attendee not found.")
        val isCorrection = student.attendanceStatus == AttendanceStatus.PRESENT.name && targetStatus == AttendanceStatus.PENDING
        if (isCorrection) {
            require(reasonNote.isNotBlank()) { "A correction reason is required for attendance overrides." }
        }
        val activePass = db.passDao().getActiveForStudent(student.id)
        val config = db.eventConfigDao().getConfig()
        val eventKey = config?.eventIdKey?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY }
            ?: DefaultEventConstants.DEFAULT_EVENT_KEY
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val idempotencyKey = "manual_att_${student.id}_${UUID.randomUUID().toString().take(8)}"

        val record = AttendanceRecordEntity(
            id = UUID.randomUUID().toString(),
            studentId = student.id,
            passId = activePass?.id,
            status = targetStatus.name,
            method = if (targetStatus == AttendanceStatus.PRESENT) CheckInMethod.MANUAL_OVERRIDE.name else CheckInMethod.NONE.name,
            scannedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
            scannedByName = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            terminalLabel = AuthAndConfigRepository.LOCAL_TERMINAL_LABEL,
            reasonNote = reasonNote.trim().ifBlank { "Manual desk check-in" },
            isCorrection = isCorrection,
            timestamp = now,
            eventId = student.eventId,
            deviceId = deviceId,
            idempotencyKey = idempotencyKey,
            serverVersion = 1L,
            syncStatus = "LOCAL",
            hasConflict = false
        )
        val updatedStudent = student.copy(
            attendanceStatus = targetStatus.name,
            checkInMethod = if (targetStatus == AttendanceStatus.PRESENT) CheckInMethod.MANUAL_OVERRIDE.name else CheckInMethod.NONE.name,
            checkInTimestamp = if (targetStatus == AttendanceStatus.PRESENT) now else null,
            updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = student.serverVersion + 1L,
            syncStatus = "LOCAL"
        )
        val audit = authRepo.buildAuditEntity(
            action = if (isCorrection) "ATTENDANCE_CORRECTION" else "MANUAL_CHECK_IN",
            module = AppModule.ATTENDANCE,
            targetId = student.id,
            details = "${student.fullName} -> ${targetStatus.displayName} (${reasonNote.ifBlank { "Desk entry" }})",
            deviceId = deviceId,
            timestamp = now,
            eventId = student.eventId
        )

        db.withTransaction {
            db.attendanceDao().insert(record)
            db.studentDao().update(updatedStudent)
            if (activePass != null) {
                if (targetStatus == AttendanceStatus.PRESENT) {
                    db.checkInLockDao().insertIgnore(
                        CheckInLockEntity(
                            passId = activePass.id,
                            studentId = student.id,
                            passCode = activePass.passCode,
                            eventIdKey = activePass.eventIdKey.ifBlank { eventKey },
                            terminalId = AuthAndConfigRepository.LOCAL_TERMINAL_LABEL,
                            checkedInBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                            checkedInAt = now,
                            status = "CHECKED_IN"
                        )
                    )
                } else if (isCorrection) {
                    db.checkInLockDao().deleteByPassId(activePass.id)
                }
            }
            db.auditLogDao().insert(audit)
        }
    }

    fun isWhatsAppInstalled(): Boolean {
        val pm = context.packageManager
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        return packages.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    fun renderTemplateMessage(
        student: StudentEntity,
        pass: PassEntity?,
        config: EventConfigEntity?,
        templateType: WhatsAppTemplateType,
        customBody: String? = null
    ): String {
        val eventTitle = config?.eventTitle?.ifBlank { "Your Event Name" } ?: "Your Event Name"
        val attr = config?.organizerAttribution?.takeIf { it.isNotBlank() }
            ?: config?.organizingOrg?.takeIf { it.isNotBlank() }
            ?: ""
        val schedule = DateTimeUtils.formatScheduleSummary(config)
        val venueLine = when {
            config == null || config.venue.isBlank() -> "Venue: To be announced"
            config.venueAddress.isNotBlank() -> "Venue: ${config.venue} (${config.venueAddress})"
            else -> "Venue: ${config.venue}"
        }
        val mapsLine = if (!config?.mapsUrl.isNullOrBlank()) "Location Map: ${config!!.mapsUrl}\n" else ""
        val variantLabel = pass?.variant?.let { raw ->
            PassVariant.entries.firstOrNull { it.name == raw }?.displayName
        } ?: PassVariant.STANDARD.displayName

        val orgName = config?.waOrganizerName?.trim().orEmpty()
        val orgPhone = config?.waOrganizerPhone?.trim().orEmpty()
        val organizerLine = when {
            orgName.isNotBlank() && orgPhone.isNotBlank() -> "Organizer Contact: $orgName ($orgPhone)"
            orgName.isNotBlank() -> "Organizer Contact: $orgName"
            orgPhone.isNotBlank() -> "Organizer Contact: $orgPhone"
            else -> ""
        }

        val template = when {
            !customBody.isNullOrBlank() -> customBody
            templateType == WhatsAppTemplateType.INVITATION ->
                config?.waInviteTemplate?.ifBlank { null }
                    ?: "Hello {name},\nYou are invited to {event} at {venue}.\n{schedule}\n{organizerLine}"
            templateType == WhatsAppTemplateType.PAYMENT_REMINDER ->
                config?.waReminderTemplate?.ifBlank { null }
                    ?: "Hello {name},\nFriendly reminder regarding your registration for {event}.\n{organizerLine}"
            else ->
                config?.waPassTemplate?.ifBlank { null }
                    ?: "Hello {name},\nYour {variant} for {event} is ready.\n\nPass Code: {passCode}\n{schedule}\n{venue}\n{mapsLine}{attribution}\n\nPlease present your pass at the entrance for check-in."
        }

        return template
            .replace("{name}", student.fullName)
            .replace("{event}", eventTitle)
            .replace("{attribution}", attr)
            .replace("{venue}", venueLine)
            .replace("{schedule}", schedule)
            .replace("{variant}", variantLabel)
            .replace("{passCode}", pass?.passCode ?: "Pending Issue")
            .replace("{organizerName}", orgName.ifBlank { "Event Organizer" })
            .replace("{organizerPhone}", orgPhone)
            .replace("{organizerLine}", organizerLine)
            .replace("{mapsLine}", mapsLine)
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    suspend fun queueWhatsAppDispatch(
        studentIds: List<String>,
        templateType: WhatsAppTemplateType = WhatsAppTemplateType.PASS_DELIVERY
    ): Result<Int> = runCatching {
        val config = db.eventConfigDao().getConfig()
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val logs = mutableListOf<WhatsAppLogEntity>()
        for (studentId in studentIds) {
            val student = db.studentDao().getById(studentId) ?: continue
            if (student.normalizedWhatsapp.isBlank()) continue
            val activePass = db.passDao().getActiveForStudent(studentId)
            if (templateType == WhatsAppTemplateType.PASS_DELIVERY && activePass == null) continue
            logs.add(
                WhatsAppLogEntity(
                    id = UUID.randomUUID().toString(),
                    studentId = student.id,
                    passId = activePass?.id,
                    recipientName = student.fullName,
                    normalizedWhatsapp = student.normalizedWhatsapp,
                    messageBody = renderTemplateMessage(student, activePass, config, templateType),
                    status = WhatsAppDeliveryStatus.PREPARED.name,
                    attemptCount = 0,
                    lastError = null,
                    updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
                    createdAt = now,
                    updatedAt = now,
                    templateType = templateType.name,
                    eventId = student.eventId,
                    initiatedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
                    deviceId = deviceId,
                    serverVersion = 1L,
                    syncStatus = "LOCAL"
                )
            )
        }
        if (logs.isNotEmpty()) {
            val eventId = config?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
                ?: DefaultEventConstants.DEFAULT_EVENT_UUID
            val audit = authRepo.buildAuditEntity(
                action = "DISPATCH_QUEUE_CREATED",
                module = AppModule.WHATSAPP,
                targetId = "${logs.size}_items",
                details = "Prepared ${logs.size} ${templateType.displayName} message(s)",
                deviceId = deviceId,
                timestamp = now,
                eventId = eventId
            )
            db.withTransaction {
                db.whatsAppLogDao().upsertAll(logs)
                db.auditLogDao().insert(audit)
            }
        }
        logs.size
    }

    suspend fun updateWhatsAppMessage(
        logId: String,
        newBody: String
    ): Result<WhatsAppLogEntity> = runCatching {
        val existing = db.whatsAppLogDao().getById(logId)
            ?: throw IllegalArgumentException("Dispatch queue record not found.")
        val clean = newBody.trim()
        require(clean.isNotBlank()) { "Message body cannot be empty." }
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val updated = existing.copy(
            messageBody = clean,
            updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = existing.serverVersion + 1L,
            syncStatus = "LOCAL"
        )
        db.whatsAppLogDao().upsert(updated)
        updated
    }

    suspend fun markWhatsAppStatus(
        logId: String,
        newStatus: WhatsAppDeliveryStatus,
        errorNote: String? = null
    ): Result<WhatsAppLogEntity> = runCatching {
        val existing = db.whatsAppLogDao().getById(logId)
            ?: throw IllegalArgumentException("Dispatch queue record not found.")
        val now = System.currentTimeMillis()
        val deviceId = authRepo.currentDeviceId()
        val nextAttempts = if (newStatus == WhatsAppDeliveryStatus.OPENED_IN_WHATSAPP || newStatus == WhatsAppDeliveryStatus.API_ACCEPTED) {
            existing.attemptCount + 1
        } else {
            existing.attemptCount
        }
        val updated = existing.copy(
            status = newStatus.name,
            attemptCount = nextAttempts,
            lastError = if (newStatus == WhatsAppDeliveryStatus.FAILED) errorNote?.ifBlank { "Delivery marked failed" } else null,
            updatedBy = AuthAndConfigRepository.LOCAL_ACTOR_NAME,
            initiatedByOrganizerId = AuthAndConfigRepository.LOCAL_ACTOR_ID,
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = existing.serverVersion + 1L,
            syncStatus = "LOCAL"
        )
        val audit = authRepo.buildAuditEntity(
            action = "DISPATCH_STATUS_${newStatus.name}",
            module = AppModule.WHATSAPP,
            targetId = updated.id,
            details = "${updated.recipientName} (${updated.normalizedWhatsapp}) -> ${newStatus.displayName}",
            deviceId = deviceId,
            timestamp = now,
            eventId = updated.eventId
        )
        db.withTransaction {
            db.whatsAppLogDao().upsert(updated)
            db.auditLogDao().insert(audit)
        }
        updated
    }

    suspend fun sendViaWhatsAppCloudApi(
        logId: String,
        bearerToken: String
    ): Result<WhatsAppLogEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val config = db.eventConfigDao().getConfig()
            if (config == null || !config.waCloudApiEnabled || config.waBusinessEndpointUrl.isBlank()) {
                throw IllegalStateException("Messaging Cloud API endpoint is not enabled in Dispatch Configuration.")
            }
            val token = bearerToken.trim()
            require(token.isNotBlank()) { "Enter your Cloud API bearer token to send via API." }
            val existing = db.whatsAppLogDao().getById(logId)
                ?: throw IllegalArgumentException("Dispatch record not found.")

            val targetUrl = URL(config.waBusinessEndpointUrl.trim())
            val conn = (targetUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", existing.normalizedWhatsapp.removePrefix("+"))
                put("type", "text")
                put("text", JSONObject().apply { put("body", existing.messageBody) })
            }.toString()

            val code = try {
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
            } finally {
                conn.disconnect()
            }

            if (code in 200..299) {
                markWhatsAppStatus(logId, WhatsAppDeliveryStatus.API_ACCEPTED).getOrThrow()
            } else {
                markWhatsAppStatus(logId, WhatsAppDeliveryStatus.FAILED, "Cloud API HTTP $code").getOrThrow()
                throw IllegalStateException("Messaging Cloud API returned HTTP $code")
            }
        }
    }
}
