package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CountdownStyle
import com.example.data.model.PermissionSet
import com.example.service.DateTimeUtils
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Database(
    entities = [
        OrganizerEntity::class,
        EventEntity::class,
        AuthorizedDeviceEntity::class,
        EventConfigEntity::class,
        StudentEntity::class,
        StudentContactEntity::class,
        PaymentTransactionEntity::class,
        PassEntity::class,
        AttendanceRecordEntity::class,
        ExpenseEntity::class,
        RefundEntity::class,
        WhatsAppLogEntity::class,
        ImportHistoryEntity::class,
        AuditLogEntity::class,
        CheckInLockEntity::class,
        SyncOutboxEntity::class,
        SyncMetadataEntity::class,
        DeletedRecordTombstoneEntity::class,
        SyncConflictEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class GatherDeskDatabase : RoomDatabase() {
    abstract fun organizerDao(): OrganizerDao
    abstract fun eventDao(): EventDao
    abstract fun authorizedDeviceDao(): AuthorizedDeviceDao
    abstract fun eventConfigDao(): EventConfigDao
    abstract fun studentDao(): StudentDao
    abstract fun studentContactDao(): StudentContactDao
    abstract fun paymentDao(): PaymentDao
    abstract fun passDao(): PassDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun refundDao(): RefundDao
    abstract fun whatsAppLogDao(): WhatsAppLogDao
    abstract fun importHistoryDao(): ImportHistoryDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun checkInLockDao(): CheckInLockDao
    abstract fun syncOutboxDao(): SyncOutboxDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun deletedRecordDao(): DeletedRecordDao
    abstract fun syncConflictDao(): SyncConflictDao

    companion object {
        const val DATABASE_NAME = "gatherdesk_sovereign.db"

        /**
         * Safe non-destructive migration from v1 to v2.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE event_config ADD COLUMN venueAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN mapsUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN eventTimezone TEXT NOT NULL DEFAULT 'Asia/Karachi'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN countdownTitle TEXT NOT NULL DEFAULT 'Your Event Name'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN countdownSubtitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN countdownTime TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN isCountdownVisible INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE event_config ADD COLUMN countdownStyle TEXT NOT NULL DEFAULT 'EXECUTIVE_GRID'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN animationsEnabled INTEGER NOT NULL DEFAULT 1")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_students_updatedAt ON students(updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_passes_studentId_status ON passes(studentId, status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attendance_records_studentId_timestamp ON attendance_records(studentId, timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_whatsapp_logs_studentId_status ON whatsapp_logs(studentId, status)")
            }
        }

        /**
         * Safe non-destructive migration from v2 to v3.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE event_config ADD COLUMN eventIdKey TEXT NOT NULL DEFAULT 'EVENT-001'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waCountryCode TEXT NOT NULL DEFAULT '+92'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waOrganizerName TEXT NOT NULL DEFAULT 'Muhammad Abdul Samad Tariq'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waOrganizerPhone TEXT NOT NULL DEFAULT '+92 3006634470'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waInviteTemplate TEXT NOT NULL DEFAULT 'Assalam-o-Alaikum {name},\nYou are invited to {event} ({attribution}) at {venue}.\nSchedule: {schedule}\nOrganizer Contact: {organizerName} ({organizerPhone})'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waReminderTemplate TEXT NOT NULL DEFAULT 'Assalam-o-Alaikum {name},\nFriendly reminder regarding your registration & fee contribution for {event}.\nPlease contact {organizerName} ({organizerPhone}) for assistance.'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waPassTemplate TEXT NOT NULL DEFAULT 'Assalam-o-Alaikum {name},\nYour official {variant} for {event} is ready.\n\nPass Code: {passCode}\n{schedule}\n{venue}\n{mapsLine}{attribution}\n\nPlease present your attached QR pass card at the entrance desk for verification.'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waCloudApiEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waPhoneNumberId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN waBusinessEndpointUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN cloudWorkspaceId TEXT NOT NULL DEFAULT 'gt2026-riuf-shared'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN lastCloudSyncAt INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE passes ADD COLUMN eventIdKey TEXT NOT NULL DEFAULT 'EVENT-001'")
                db.execSQL("ALTER TABLE whatsapp_logs ADD COLUMN templateType TEXT NOT NULL DEFAULT 'PASS_DELIVERY'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS check_in_locks (
                        passId TEXT NOT NULL PRIMARY KEY,
                        studentId TEXT NOT NULL,
                        passCode TEXT NOT NULL,
                        eventIdKey TEXT NOT NULL,
                        terminalId TEXT NOT NULL,
                        checkedInBy TEXT NOT NULL,
                        checkedInAt INTEGER NOT NULL,
                        status TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_check_in_locks_studentId ON check_in_locks(studentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_check_in_locks_eventIdKey ON check_in_locks(eventIdKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_outbox (
                        id TEXT NOT NULL PRIMARY KEY,
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        payloadJson TEXT NOT NULL,
                        status TEXT NOT NULL,
                        attemptCount INTEGER NOT NULL,
                        lastError TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_outbox_status ON sync_outbox(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_outbox_entityType ON sync_outbox(entityType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_outbox_createdAt ON sync_outbox(createdAt)")

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO check_in_locks (passId, studentId, passCode, eventIdKey, terminalId, checkedInBy, checkedInAt, status)
                    SELECT p.id, s.id, p.passCode, p.eventIdKey, 'MIGRATED',
                           COALESCE(NULLIF(s.updatedBy, ''), 'System'),
                           COALESCE(s.checkInTimestamp, s.updatedAt),
                           'CHECKED_IN'
                    FROM passes p
                    INNER JOIN students s ON p.studentId = s.id
                    WHERE s.attendanceStatus = 'PRESENT' AND p.status = 'ACTIVE'
                    """.trimIndent()
                )
            }
        }

        /**
         * Safe non-destructive migration from v3 to v4:
         * - Adds multi-device sync metadata, soft-delete tombstones, and event scoping
         * - Creates normalized `events`, `student_contacts`, append-only `payments`,
         *   `synchronization_metadata`, `deleted_records`, and `sync_conflicts`
         * - Backfills initial payment transactions and contacts from existing students
         *   without altering or deleting any existing records.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val eventId = DefaultEventConstants.DEFAULT_EVENT_UUID

                db.execSQL("ALTER TABLE organizers ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE organizers ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")

                db.execSQL("ALTER TABLE authorized_devices ADD COLUMN appVersion TEXT NOT NULL DEFAULT '1.0'")
                db.execSQL("ALTER TABLE authorized_devices ADD COLUMN deviceStatus TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE authorized_devices ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE event_config ADD COLUMN eventUuid TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE event_config ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")

                db.execSQL("ALTER TABLE students ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE students ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE students ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE students ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")
                db.execSQL("ALTER TABLE students ADD COLUMN deletedAt INTEGER")
                db.execSQL("DROP INDEX IF EXISTS index_students_normalizedWhatsapp")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_students_normalizedWhatsapp ON students(normalizedWhatsapp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_students_eventId ON students(eventId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_students_deletedAt ON students(deletedAt)")

                db.execSQL("ALTER TABLE passes ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE passes ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE passes ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE passes ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")
                db.execSQL("ALTER TABLE passes ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE passes ADD COLUMN deletedAt INTEGER")
                db.execSQL("UPDATE passes SET updatedAt = issuedAt WHERE updatedAt = 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_passes_eventId ON passes(eventId)")

                db.execSQL("ALTER TABLE attendance_records ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE attendance_records ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE attendance_records ADD COLUMN idempotencyKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE attendance_records ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE attendance_records ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")
                db.execSQL("ALTER TABLE attendance_records ADD COLUMN hasConflict INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE attendance_records SET idempotencyKey = 'att_mig_' || id WHERE idempotencyKey = ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attendance_records_idempotencyKey ON attendance_records(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attendance_records_eventId ON attendance_records(eventId)")

                db.execSQL("ALTER TABLE expenses ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE expenses ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN deletedAt INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_deletedAt ON expenses(deletedAt)")

                db.execSQL("ALTER TABLE refunds ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE refunds ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE refunds ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE refunds ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")

                db.execSQL("ALTER TABLE whatsapp_logs ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE whatsapp_logs ADD COLUMN initiatedByOrganizerId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE whatsapp_logs ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE whatsapp_logs ADD COLUMN serverVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE whatsapp_logs ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")

                db.execSQL("ALTER TABLE import_history ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE import_history ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE audit_logs ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE audit_logs ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE audit_logs ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_PENDING'")

                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN operationId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN recordId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN eventId TEXT NOT NULL DEFAULT '$eventId'")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN payloadVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN idempotencyKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN serverAckStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("UPDATE sync_outbox SET operationId = id, recordId = entityId, idempotencyKey = id WHERE recordId = ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_outbox_idempotencyKey ON sync_outbox(idempotencyKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS events (
                        id TEXT NOT NULL PRIMARY KEY,
                        eventIdKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        organizerAttribution TEXT NOT NULL,
                        institutionContext TEXT NOT NULL,
                        isActive INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        createdBy TEXT NOT NULL,
                        updatedBy TEXT NOT NULL,
                        deviceId TEXT NOT NULL,
                        serverVersion INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        deletedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_events_eventIdKey ON events(eventIdKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS student_contacts (
                        id TEXT NOT NULL PRIMARY KEY,
                        studentId TEXT NOT NULL,
                        eventId TEXT NOT NULL,
                        whatsappNumber TEXT NOT NULL,
                        normalizedWhatsapp TEXT NOT NULL,
                        isPrimary INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deviceId TEXT NOT NULL,
                        serverVersion INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_student_contacts_studentId ON student_contacts(studentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_student_contacts_eventId_normalizedWhatsapp ON student_contacts(eventId, normalizedWhatsapp)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payments (
                        id TEXT NOT NULL PRIMARY KEY,
                        eventId TEXT NOT NULL,
                        studentId TEXT NOT NULL,
                        paymentMode TEXT NOT NULL,
                        amountPaisa INTEGER NOT NULL,
                        cashAmountPaisa INTEGER NOT NULL,
                        onlineAmountPaisa INTEGER NOT NULL,
                        transactionRef TEXT NOT NULL,
                        paymentDate TEXT NOT NULL,
                        recordedByOrganizerId TEXT NOT NULL,
                        recordedByName TEXT NOT NULL,
                        isReversal INTEGER NOT NULL,
                        reversesPaymentId TEXT,
                        reasonNote TEXT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        deviceId TEXT NOT NULL,
                        serverVersion INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_studentId ON payments(studentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_eventId ON payments(eventId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_payments_idempotencyKey ON payments(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_createdAt ON payments(createdAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS synchronization_metadata (
                        `key` TEXT NOT NULL PRIMARY KEY,
                        lastServerSeq INTEGER NOT NULL,
                        lastPullAt INTEGER NOT NULL,
                        lastPushAt INTEGER NOT NULL,
                        lastRealtimeAt INTEGER NOT NULL,
                        deviceId TEXT NOT NULL,
                        activeEventId TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS deleted_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        eventId TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        recordId TEXT NOT NULL,
                        deletedBy TEXT NOT NULL,
                        deviceId TEXT NOT NULL,
                        deletedAt INTEGER NOT NULL,
                        syncedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_deleted_records_entityType_recordId ON deleted_records(entityType, recordId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_deleted_records_deletedAt ON deleted_records(deletedAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_conflicts (
                        id TEXT NOT NULL PRIMARY KEY,
                        eventId TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        recordId TEXT NOT NULL,
                        localSummary TEXT NOT NULL,
                        remoteSummary TEXT NOT NULL,
                        localSnapshotJson TEXT NOT NULL,
                        remoteSnapshotJson TEXT NOT NULL,
                        conflictReason TEXT NOT NULL,
                        status TEXT NOT NULL,
                        detectedAt INTEGER NOT NULL,
                        resolvedBy TEXT,
                        resolvedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_conflicts_status ON sync_conflicts(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_conflicts_entityType_recordId ON sync_conflicts(entityType, recordId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_conflicts_detectedAt ON sync_conflicts(detectedAt)")

                // Backfill initial event row from existing event_config if present
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO events (
                        id, eventIdKey, title, organizerAttribution, institutionContext,
                        isActive, createdAt, updatedAt, createdBy, updatedBy, deviceId, serverVersion, syncStatus, deletedAt
                    )
                    VALUES (
                        '$eventId',
                        COALESCE((SELECT eventIdKey FROM event_config WHERE id = 1), 'EVENT-001'),
                        COALESCE((SELECT eventTitle FROM event_config WHERE id = 1), 'Your Event Name'),
                        COALESCE((SELECT organizerAttribution FROM event_config WHERE id = 1), 'Your Organization'),
                        'Your Venue',
                        1,
                        COALESCE((SELECT updatedAt FROM event_config WHERE id = 1), 0),
                        COALESCE((SELECT updatedAt FROM event_config WHERE id = 1), 0),
                        'system',
                        COALESCE((SELECT updatedBy FROM event_config WHERE id = 1), 'system'),
                        'migrated',
                        1,
                        'SYNCED',
                        NULL
                    )
                    """.trimIndent()
                )

                // Backfill primary student_contacts from existing students
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO student_contacts (
                        id, studentId, eventId, whatsappNumber, normalizedWhatsapp, isPrimary,
                        createdAt, updatedAt, deviceId, serverVersion, syncStatus
                    )
                    SELECT 'contact_' || id, id, eventId, whatsappNumber, normalizedWhatsapp, 1,
                           createdAt, updatedAt, deviceId, 1, 'LOCAL_PENDING'
                    FROM students
                    """.trimIndent()
                )

                // Backfill initial append-only payments from pre-v4 student contributions
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO payments (
                        id, eventId, studentId, paymentMode, amountPaisa, cashAmountPaisa, onlineAmountPaisa,
                        transactionRef, paymentDate, recordedByOrganizerId, recordedByName,
                        isReversal, reversesPaymentId, reasonNote, idempotencyKey, deviceId,
                        serverVersion, syncStatus, createdAt
                    )
                    SELECT 'pay_mig_' || id, eventId, id, paymentMode, amountPaidPaisa, cashAmountPaisa, onlineAmountPaisa,
                           transactionRef, paymentDate, 'org_samad', COALESCE(NULLIF(createdBy, ''), 'Super Admin'),
                           0, NULL, 'Migrated initial contribution ledger entry', 'pay_mig_' || id, deviceId,
                           1, 'LOCAL_PENDING', createdAt
                    FROM students
                    WHERE amountPaidPaisa > 0 AND deletedAt IS NULL
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO synchronization_metadata (
                        `key`, lastServerSeq, lastPullAt, lastPushAt, lastRealtimeAt, deviceId, activeEventId
                    ) VALUES ('default', 0, 0, 0, 0, '', '$eventId')
                    """.trimIndent()
                )
            }
        }

        /**
         * Safe non-destructive migration from v4 to v5:
         * - Removes deprecated third organizer (`org_ahmad` / Terminal C) and its registered devices
         *   while preserving all students, payments, passes, attendance, expenses, refunds, and audit logs.
         * - Grants Pass Studio (`canUsePassStudio = true`) to `org_aliyan` (Terminal B) if missing.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM authorized_devices WHERE organizerId = 'org_ahmad'")
                db.execSQL("DELETE FROM organizers WHERE id = 'org_ahmad'")
                val defaultOrgPerms = Json.encodeToString(PermissionSet.organizerDefault())
                db.execSQL(
                    """
                    UPDATE organizers
                    SET permissionsJson = CASE
                        WHEN permissionsJson IS NULL OR trim(permissionsJson) = '' OR trim(permissionsJson) = '{}'
                            THEN '$defaultOrgPerms'
                        ELSE replace(permissionsJson, '"canUsePassStudio":false', '"canUsePassStudio":true')
                    END,
                    serverVersion = serverVersion + 1
                    WHERE id = 'org_aliyan'
                    """.trimIndent()
                )
            }
        }

        /**
         * Non-destructive migration from v5 to v6:
         * Adds international currency/date/time, custom logo, pass design JSON,
         * custom guidelines JSON, attendee field policy JSON, and multi-event metadata.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN category TEXT NOT NULL DEFAULT 'CONFERENCE'")
                db.execSQL("ALTER TABLE events ADD COLUMN city TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE events ADD COLUMN country TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE events ADD COLUMN configJson TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE event_config ADD COLUMN eventCategory TEXT NOT NULL DEFAULT 'CONFERENCE'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN venueCity TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN venueCountry TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN organizingOrg TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN organizingTeam TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN organizerEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN registrationFeeMinor INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE event_config ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'USD'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN isFreeEvent INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE event_config ADD COLUMN registrationInstructions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN dateFormatStyle TEXT NOT NULL DEFAULT 'MEDIUM_MMM_DD_YYYY'")
                db.execSQL("ALTER TABLE event_config ADD COLUMN use24HourTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE event_config ADD COLUMN customLogoPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN passDesignJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN guidelinesJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE event_config ADD COLUMN attendeeFieldPolicyJson TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE students ADD COLUMN email TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE students ADD COLUMN organization TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE students ADD COLUMN registrationNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE students ADD COLUMN roleOrGroup TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE students ADD COLUMN customFieldsJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        @Volatile
        private var INSTANCE: GatherDeskDatabase? = null

        fun getInstance(context: Context): GatherDeskDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GatherDeskDatabase::class.java,
                    DATABASE_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        suspend fun seedInitialStructure(database: GatherDeskDatabase) {
            val now = System.currentTimeMillis()

            val defaultConfig = EventConfigEntity(
                id = 1,
                eventTitle = "Your Event Name",
                eventDescription = "",
                eventDate = "",
                isDateTba = true,
                startTime = "",
                endTime = "",
                venue = "",
                organizerAttribution = "",
                expectedMinAttendance = null,
                expectedMaxAttendance = null,
                antiPassbackMinutes = 180,
                zeroKnowledgePrivacy = true,
                updatedBy = "",
                updatedAt = now,
                venueAddress = "",
                mapsUrl = "",
                eventTimezone = DateTimeUtils.DEFAULT_TIMEZONE_ID,
                countdownTitle = "Your Event Name",
                countdownSubtitle = "",
                countdownTime = "",
                isCountdownVisible = true,
                countdownStyle = CountdownStyle.EXECUTIVE_GRID.name,
                animationsEnabled = true,
                eventIdKey = DefaultEventConstants.DEFAULT_EVENT_KEY,
                waCountryCode = "+1",
                waOrganizerName = "",
                waOrganizerPhone = "",
                cloudWorkspaceId = "local-workspace",
                eventUuid = DefaultEventConstants.DEFAULT_EVENT_UUID,
                currencyCode = "USD",
                isFreeEvent = true
            )

            if (database.eventDao().getAll().isEmpty()) {
                database.eventDao().insertIgnore(
                    EventEntity(
                        id = DefaultEventConstants.DEFAULT_EVENT_UUID,
                        eventIdKey = DefaultEventConstants.DEFAULT_EVENT_KEY,
                        title = "Your Event Name",
                        organizerAttribution = "",
                        institutionContext = "",
                        createdAt = now,
                        updatedAt = now,
                        configJson = Json.encodeToString(defaultConfig)
                    )
                )
            }

            if (database.eventConfigDao().getConfig() == null) {
                database.eventConfigDao().upsert(defaultConfig)
            }

            if (database.syncMetadataDao().get() == null) {
                database.syncMetadataDao().upsert(SyncMetadataEntity())
            }
        }
    }
}
