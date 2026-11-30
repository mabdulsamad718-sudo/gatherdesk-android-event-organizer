package com.example.service

import android.content.Context
import com.example.data.local.AttendanceRecordEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.AuthorizedDeviceEntity
import com.example.data.local.DeletedRecordTombstoneEntity
import com.example.data.local.EventConfigEntity
import com.example.data.local.EventEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.OrganizerEntity
import com.example.data.local.PassEntity
import com.example.data.local.PaymentTransactionEntity
import com.example.data.local.RefundEntity
import com.example.data.local.StudentContactEntity
import com.example.data.local.StudentEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.local.WhatsAppLogEntity
import com.example.security.SecurityUtils
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class BackupPayload(
    val organizers: List<OrganizerEntity> = emptyList(),
    val authorizedDevices: List<AuthorizedDeviceEntity> = emptyList(),
    val eventConfig: EventConfigEntity?,
    val students: List<StudentEntity>,
    val passes: List<PassEntity>,
    val attendanceRecords: List<AttendanceRecordEntity>,
    val expenses: List<ExpenseEntity>,
    val refunds: List<RefundEntity>,
    val whatsAppLogs: List<WhatsAppLogEntity>,
    val importHistory: List<ImportHistoryEntity>,
    val auditLogs: List<AuditLogEntity>,
    // v2 multi-device relational backup extensions (defaulted for v1 backward compatibility)
    val events: List<EventEntity> = emptyList(),
    val studentContacts: List<StudentContactEntity> = emptyList(),
    val payments: List<PaymentTransactionEntity> = emptyList(),
    val deletedRecords: List<DeletedRecordTombstoneEntity> = emptyList(),
    val syncConflicts: List<SyncConflictEntity> = emptyList()
)

@Serializable
data class BackupBundle(
    val app: String = "GatherDesk",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val exportedBy: String,
    val sha256Checksum: String,
    val payload: BackupPayload
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

sealed class BackupValidationResult {
    data class Valid(val bundle: BackupBundle) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

object BackupRestoreService {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val compactJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val v1CompatCompactJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun buildSignedBackupJson(payload: BackupPayload, exportedBy: String, now: Long = System.currentTimeMillis()): String {
        val canonicalPayload = compactJson.encodeToString(payload)
        val checksum = SecurityUtils.sha256Hex(canonicalPayload)
        val bundle = BackupBundle(
            app = "GatherDesk",
            schemaVersion = BackupBundle.CURRENT_SCHEMA_VERSION,
            exportedAt = now,
            exportedBy = exportedBy,
            sha256Checksum = checksum,
            payload = payload
        )
        return json.encodeToString(bundle)
    }

    fun validateBackupJson(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) return BackupValidationResult.Invalid("Backup file is empty.")
        val bundle = try {
            json.decodeFromString<BackupBundle>(rawJson)
        } catch (e: Exception) {
            return BackupValidationResult.Invalid("Invalid GatherDesk backup schema: ${e.message}")
        }
        if (bundle.app != "GatherDesk") {
            return BackupValidationResult.Invalid("Unrecognized backup application identifier.")
        }
        if (bundle.schemaVersion < 1 || bundle.schemaVersion > BackupBundle.CURRENT_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid("Unsupported backup schema version: ${bundle.schemaVersion}.")
        }
        val expectedChecksum = SecurityUtils.sha256Hex(compactJson.encodeToString(bundle.payload))
        val matchesCanonical = expectedChecksum.equals(bundle.sha256Checksum, ignoreCase = true)
        val matchesV1Fallback = if (!matchesCanonical && bundle.schemaVersion == 1) {
            SecurityUtils.sha256Hex(v1CompatCompactJson.encodeToString(bundle.payload))
                .equals(bundle.sha256Checksum, ignoreCase = true)
        } else {
            false
        }
        if (!matchesCanonical && !matchesV1Fallback) {
            return BackupValidationResult.Invalid("Checksum verification failed. The backup file may be corrupted or tampered with.")
        }
        val studentIds = bundle.payload.students.map { it.id }.toSet()
        val orphanPasses = bundle.payload.passes.count { it.studentId !in studentIds }
        if (orphanPasses > 0) {
            return BackupValidationResult.Invalid("Backup failed consistency check: $orphanPasses pass(es) reference missing students.")
        }
        val orphanAttendance = bundle.payload.attendanceRecords.count { it.studentId !in studentIds }
        if (orphanAttendance > 0) {
            return BackupValidationResult.Invalid("Backup failed consistency check: $orphanAttendance attendance record(s) reference missing students.")
        }
        val orphanPayments = bundle.payload.payments.count { it.studentId !in studentIds }
        if (orphanPayments > 0) {
            return BackupValidationResult.Invalid("Backup failed consistency check: $orphanPayments payment(s) reference missing students.")
        }
        return BackupValidationResult.Valid(bundle)
    }

    fun writeSafetyBackupFile(context: Context, payload: BackupPayload, actorName: String): File {
        val dir = File(context.filesDir, "safety_backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "gatherdesk_pre_restore_$stamp.json")
        file.writeText(buildSignedBackupJson(payload, actorName))
        return file
    }

    fun listSafetyBackups(context: Context): List<File> {
        val dir = File(context.filesDir, "safety_backups")
        return dir.listFiles()?.filter { it.isFile && it.extension == "json" }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
}
