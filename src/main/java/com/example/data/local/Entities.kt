package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object DefaultEventConstants {
    const val DEFAULT_EVENT_UUID = "11111111-2026-4000-8000-000000000001"
    const val DEFAULT_EVENT_KEY = "EVENT-001"
}

@Immutable
@Serializable
@Entity(
    tableName = "organizers",
    indices = [Index(value = ["mobile"], unique = true)]
)
data class OrganizerEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val program: String,
    val semester: String,
    val role: String,
    val mobile: String,
    val terminalLabel: String,
    val avatarKey: String,
    val passcodeHash: String,
    val passcodeSalt: String,
    val isPasscodeSet: Boolean,
    val isActive: Boolean,
    val permissionsJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val serverVersion: Long = 1L,
    val syncStatus: String = "SYNCED"
)

@Immutable
@Serializable
@Entity(
    tableName = "events",
    indices = [Index(value = ["eventIdKey"], unique = true)]
)
data class EventEntity(
    @PrimaryKey val id: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val eventIdKey: String = DefaultEventConstants.DEFAULT_EVENT_KEY,
    val title: String = "Your Event Name",
    val organizerAttribution: String = "",
    val institutionContext: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "system",
    val updatedBy: String = "system",
    val deviceId: String = "system",
    val serverVersion: Long = 1L,
    val syncStatus: String = "SYNCED",
    val deletedAt: Long? = null,
    // v6 generic event metadata & per-event config snapshot
    val category: String = "CONFERENCE",
    val city: String = "",
    val country: String = "",
    val configJson: String = ""
)

@Immutable
@Serializable
@Entity(
    tableName = "authorized_devices",
    foreignKeys = [
        ForeignKey(
            entity = OrganizerEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["organizerId"])]
)
data class AuthorizedDeviceEntity(
    @PrimaryKey val deviceId: String,
    val deviceName: String,
    val organizerId: String,
    val isAuthorized: Boolean,
    val authorizedBy: String,
    val authorizedAt: Long,
    val lastSeenAt: Long,
    val appVersion: String = "1.0",
    val deviceStatus: String = "ACTIVE",
    val lastSyncedAt: Long = 0L
)

@Immutable
@Serializable
@Entity(tableName = "event_config")
data class EventConfigEntity(
    @PrimaryKey val id: Int = 1,
    val eventTitle: String,
    val eventDescription: String,
    val eventDate: String,
    val isDateTba: Boolean,
    val startTime: String,
    val endTime: String,
    val venue: String,
    val organizerAttribution: String,
    val expectedMinAttendance: Int?,
    val expectedMaxAttendance: Int?,
    val antiPassbackMinutes: Int,
    val zeroKnowledgePrivacy: Boolean,
    val updatedBy: String,
    val updatedAt: Long,
    // v2 Event Details, Location, Countdown & Preferences
    val venueAddress: String = "",
    val mapsUrl: String = "",
    val eventTimezone: String = "",
    val countdownTitle: String = "Your Event Name",
    val countdownSubtitle: String = "",
    val countdownTime: String = "",
    val isCountdownVisible: Boolean = true,
    val countdownStyle: String = "EXECUTIVE_GRID",
    val animationsEnabled: Boolean = true,
    // v3 Event Scoping & Dispatch Config
    val eventIdKey: String = DefaultEventConstants.DEFAULT_EVENT_KEY,
    val waCountryCode: String = "+1",
    val waOrganizerName: String = "",
    val waOrganizerPhone: String = "",
    val waInviteTemplate: String = "Hello {name},\nYou are invited to {event} at {venue}.\nSchedule: {schedule}\n{organizerLine}",
    val waReminderTemplate: String = "Hello {name},\nFriendly reminder regarding your registration for {event}.\n{organizerLine}",
    val waPassTemplate: String = "Hello {name},\nYour pass for {event} is ready.\n\nPass Code: {passCode}\n{schedule}\n{venue}\n{mapsLine}{attribution}\n\nPlease present your pass at the entrance for check-in.",
    val waCloudApiEnabled: Boolean = false,
    val waPhoneNumberId: String = "",
    val waBusinessEndpointUrl: String = "",
    val cloudWorkspaceId: String = "local-workspace",
    val lastCloudSyncAt: Long = 0L,
    // v4 Sync Metadata
    val eventUuid: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL",
    // v6 International Customization, Custom Branding, Pass Design & Guidelines
    val eventCategory: String = "CONFERENCE",
    val venueCity: String = "",
    val venueCountry: String = "",
    val organizingOrg: String = "",
    val organizingTeam: String = "",
    val organizerEmail: String = "",
    val registrationFeeMinor: Long = 0L,
    val currencyCode: String = "USD",
    val isFreeEvent: Boolean = true,
    val registrationInstructions: String = "",
    val dateFormatStyle: String = "MEDIUM_MMM_DD_YYYY",
    val use24HourTime: Boolean = false,
    val customLogoPath: String = "",
    val passDesignJson: String = "",
    val guidelinesJson: String = "",
    val attendeeFieldPolicyJson: String = ""
)

@Immutable
@Serializable
@Entity(
    tableName = "students",
    indices = [
        Index(value = ["normalizedWhatsapp"]),
        Index(value = ["semester"]),
        Index(value = ["gender"]),
        Index(value = ["attendanceStatus"]),
        Index(value = ["updatedAt"]),
        Index(value = ["eventId"]),
        Index(value = ["deletedAt"])
    ]
)
data class StudentEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val photoUri: String?,
    val whatsappNumber: String,
    val normalizedWhatsapp: String,
    val department: String,
    val section: String,
    val semester: String,
    val gender: String,
    val amountPaidPaisa: Long,
    val cashAmountPaisa: Long,
    val onlineAmountPaisa: Long,
    val paymentMode: String,
    val paymentDate: String,
    val transactionRef: String,
    val passStatus: String,
    val attendanceStatus: String,
    val checkInMethod: String,
    val checkInTimestamp: Long?,
    val createdBy: String,
    val updatedBy: String,
    val createdAt: Long,
    val updatedAt: Long,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING",
    val deletedAt: Long? = null,
    // v6 generic attendee fields
    val email: String = "",
    val organization: String = "",
    val registrationNumber: String = "",
    val roleOrGroup: String = "",
    val customFieldsJson: String = "{}"
)

@Immutable
@Serializable
@Entity(
    tableName = "student_contacts",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["eventId", "normalizedWhatsapp"])
    ]
)
data class StudentContactEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val whatsappNumber: String,
    val normalizedWhatsapp: String,
    val isPrimary: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING"
)

@Immutable
@Serializable
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["eventId"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["createdAt"])
    ]
)
data class PaymentTransactionEntity(
    @PrimaryKey val id: String,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val studentId: String,
    val paymentMode: String,
    val amountPaisa: Long,
    val cashAmountPaisa: Long,
    val onlineAmountPaisa: Long,
    val transactionRef: String,
    val paymentDate: String,
    val recordedByOrganizerId: String,
    val recordedByName: String,
    val isReversal: Boolean = false,
    val reversesPaymentId: String? = null,
    val reasonNote: String = "",
    val idempotencyKey: String,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING",
    val createdAt: Long
)

@Immutable
@Serializable
@Entity(
    tableName = "passes",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["passCode"], unique = true),
        Index(value = ["qrToken"], unique = true),
        Index(value = ["status"]),
        Index(value = ["studentId", "status"]),
        Index(value = ["eventId"])
    ]
)
data class PassEntity(
    @PrimaryKey val id: String,
    val passCode: String,
    val qrToken: String,
    val studentId: String,
    val variant: String,
    val status: String,
    val issuedBy: String,
    val issuedAt: Long,
    val revokedBy: String?,
    val revokedAt: Long?,
    val revokeReason: String?,
    val eventSnapshotHash: String,
    val eventIdKey: String = DefaultEventConstants.DEFAULT_EVENT_KEY,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING",
    val updatedAt: Long = issuedAt,
    val deletedAt: Long? = null
)

@Immutable
@Serializable
@Entity(
    tableName = "attendance_records",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PassEntity::class,
            parentColumns = ["id"],
            childColumns = ["passId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["passId"]),
        Index(value = ["timestamp"]),
        Index(value = ["studentId", "timestamp"]),
        Index(value = ["idempotencyKey"]),
        Index(value = ["eventId"])
    ]
)
data class AttendanceRecordEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val passId: String?,
    val status: String,
    val method: String,
    val scannedByOrganizerId: String,
    val scannedByName: String,
    val terminalLabel: String,
    val reasonNote: String,
    val isCorrection: Boolean,
    val timestamp: Long,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val idempotencyKey: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING",
    val hasConflict: Boolean = false
)

@Immutable
@Serializable
@Entity(
    tableName = "expenses",
    indices = [Index(value = ["category"]), Index(value = ["expenseDate"]), Index(value = ["deletedAt"])]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val amountPaisa: Long,
    val expenseDate: String,
    val notes: String,
    val recordedBy: String,
    val createdAt: Long,
    val updatedAt: Long,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING",
    val deletedAt: Long? = null
)

@Immutable
@Serializable
@Entity(
    tableName = "refunds",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["studentId"]), Index(value = ["refundDate"])]
)
data class RefundEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val studentNameSnapshot: String,
    val amountPaisa: Long,
    val reason: String,
    val refundDate: String,
    val authorizedBy: String,
    val createdAt: Long,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING"
)

@Immutable
@Serializable
@Entity(
    tableName = "whatsapp_logs",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PassEntity::class,
            parentColumns = ["id"],
            childColumns = ["passId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["passId"]),
        Index(value = ["status"]),
        Index(value = ["studentId", "status"])
    ]
)
data class WhatsAppLogEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val passId: String?,
    val recipientName: String,
    val normalizedWhatsapp: String,
    val messageBody: String,
    val status: String,
    val attemptCount: Int,
    val lastError: String?,
    val updatedBy: String,
    val createdAt: Long,
    val updatedAt: Long,
    val templateType: String = "PASS_DELIVERY",
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val initiatedByOrganizerId: String = "",
    val deviceId: String = "",
    val serverVersion: Long = 1L,
    val syncStatus: String = "LOCAL_PENDING"
)

@Immutable
@Serializable
@Entity(
    tableName = "import_history",
    indices = [Index(value = ["timestamp"])]
)
data class ImportHistoryEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val totalRows: Int,
    val validRows: Int,
    val invalidRows: Int,
    val duplicateRows: Int,
    val importedBy: String,
    val summaryJson: String,
    val timestamp: Long,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = ""
)

@Immutable
@Serializable
@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["module"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actorId: String,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val module: String,
    val targetId: String?,
    val details: String,
    val timestamp: Long,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val deviceId: String = "",
    val syncStatus: String = "LOCAL_PENDING"
)

@Immutable
@Serializable
@Entity(
    tableName = "check_in_locks",
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["eventIdKey"])
    ]
)
data class CheckInLockEntity(
    @PrimaryKey val passId: String,
    val studentId: String,
    val passCode: String,
    val eventIdKey: String,
    val terminalId: String,
    val checkedInBy: String,
    val checkedInAt: Long,
    val status: String = "CHECKED_IN"
)

@Immutable
@Serializable
@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["status"]),
        Index(value = ["entityType"]),
        Index(value = ["createdAt"]),
        Index(value = ["idempotencyKey"])
    ]
)
data class SyncOutboxEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String,
    val status: String = "PENDING",
    val attemptCount: Int = 0,
    val lastError: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val operationId: String = "",
    val recordId: String = entityId,
    val deviceId: String = "",
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val payloadVersion: Long = 1L,
    val idempotencyKey: String = "",
    val serverAckStatus: String = "PENDING"
)

@Immutable
@Serializable
@Entity(tableName = "synchronization_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val key: String = "default",
    val lastServerSeq: Long = 0L,
    val lastPullAt: Long = 0L,
    val lastPushAt: Long = 0L,
    val lastRealtimeAt: Long = 0L,
    val deviceId: String = "",
    val activeEventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID
)

@Immutable
@Serializable
@Entity(
    tableName = "deleted_records",
    indices = [Index(value = ["entityType", "recordId"]), Index(value = ["deletedAt"])]
)
data class DeletedRecordTombstoneEntity(
    @PrimaryKey val id: String,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val entityType: String,
    val recordId: String,
    val deletedBy: String,
    val deviceId: String,
    val deletedAt: Long,
    val syncedAt: Long? = null
)

@Immutable
@Serializable
@Entity(
    tableName = "sync_conflicts",
    indices = [Index(value = ["status"]), Index(value = ["entityType", "recordId"]), Index(value = ["detectedAt"])]
)
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    val eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID,
    val entityType: String,
    val recordId: String,
    val localSummary: String,
    val remoteSummary: String,
    val localSnapshotJson: String,
    val remoteSnapshotJson: String,
    val conflictReason: String,
    val status: String = "OPEN",
    val detectedAt: Long,
    val resolvedBy: String? = null,
    val resolvedAt: Long? = null
)
