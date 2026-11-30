package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface OrganizerDao {
    @Query("SELECT * FROM organizers ORDER BY CASE WHEN role = 'SUPER_ADMIN' THEN 0 ELSE 1 END, createdAt ASC")
    fun observeAll(): Flow<List<OrganizerEntity>>

    @Query("SELECT * FROM organizers")
    suspend fun getAll(): List<OrganizerEntity>

    @Query("SELECT * FROM organizers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): OrganizerEntity?

    @Upsert
    suspend fun upsert(organizer: OrganizerEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(organizers: List<OrganizerEntity>)

    @Query("DELETE FROM organizers")
    suspend fun deleteAll()
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events WHERE deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE deletedAt IS NULL")
    suspend fun getAll(): List<EventEntity>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EventEntity?

    @Query("SELECT * FROM events WHERE eventIdKey = :eventKey LIMIT 1")
    suspend fun getByEventKey(eventKey: String): EventEntity?

    @Upsert
    suspend fun upsert(event: EventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(event: EventEntity)

    @Query("UPDATE events SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END WHERE deletedAt IS NULL")
    suspend fun setActiveEvent(activeId: String)

    @Query("UPDATE events SET deletedAt = :deletedAt, isActive = 0, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)

    @Query("DELETE FROM events")
    suspend fun deleteAll()
}

@Dao
interface AuthorizedDeviceDao {
    @Query("SELECT * FROM authorized_devices ORDER BY lastSeenAt DESC")
    fun observeAll(): Flow<List<AuthorizedDeviceEntity>>

    @Query("SELECT * FROM authorized_devices")
    suspend fun getAll(): List<AuthorizedDeviceEntity>

    @Query("SELECT * FROM authorized_devices WHERE deviceId = :deviceId LIMIT 1")
    suspend fun getById(deviceId: String): AuthorizedDeviceEntity?

    @Upsert
    suspend fun upsert(device: AuthorizedDeviceEntity)

    @Query("DELETE FROM authorized_devices WHERE deviceId = :deviceId")
    suspend fun deleteById(deviceId: String)

    @Query("DELETE FROM authorized_devices")
    suspend fun deleteAll()
}

@Dao
interface EventConfigDao {
    @Query("SELECT * FROM event_config WHERE id = 1 LIMIT 1")
    fun observeConfig(): Flow<EventConfigEntity?>

    @Query("SELECT * FROM event_config WHERE id = 1 LIMIT 1")
    suspend fun getConfig(): EventConfigEntity?

    @Upsert
    suspend fun upsert(config: EventConfigEntity)
}

@Dao
interface StudentDao {
    @Query("SELECT * FROM students WHERE deletedAt IS NULL ORDER BY updatedAt DESC, fullName ASC")
    fun observeAll(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE deletedAt IS NULL ORDER BY fullName ASC")
    suspend fun getAll(): List<StudentEntity>

    @Query("SELECT * FROM students ORDER BY updatedAt DESC")
    suspend fun getAllIncludingDeleted(): List<StudentEntity>

    @Query("SELECT * FROM students WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun getById(id: String): StudentEntity?

    @Query("SELECT * FROM students WHERE id = :id LIMIT 1")
    suspend fun getByIdIncludingDeleted(id: String): StudentEntity?

    @Query("SELECT * FROM students WHERE normalizedWhatsapp = :normalized AND deletedAt IS NULL LIMIT 1")
    suspend fun getByNormalizedWhatsapp(normalized: String): StudentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(student: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(students: List<StudentEntity>)

    @Upsert
    suspend fun upsert(student: StudentEntity)

    @Update
    suspend fun update(student: StudentEntity)

    @Query("UPDATE students SET deletedAt = :deletedAt, updatedAt = :deletedAt, updatedBy = :updatedBy, syncStatus = :syncStatus WHERE id IN (:ids)")
    suspend fun softDeleteByIds(ids: List<String>, deletedAt: Long, updatedBy: String, syncStatus: String = "LOCAL_PENDING")

    @Query("DELETE FROM students WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM students WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM students")
    suspend fun deleteAll()
}

@Dao
interface StudentContactDao {
    @Query("SELECT * FROM student_contacts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<StudentContactEntity>>

    @Query("SELECT * FROM student_contacts")
    suspend fun getAll(): List<StudentContactEntity>

    @Query("SELECT * FROM student_contacts WHERE studentId = :studentId")
    suspend fun getForStudent(studentId: String): List<StudentContactEntity>

    @Upsert
    suspend fun upsert(contact: StudentContactEntity)

    @Upsert
    suspend fun upsertAll(contacts: List<StudentContactEntity>)

    @Query("DELETE FROM student_contacts WHERE studentId IN (:studentIds)")
    suspend fun deleteForStudents(studentIds: List<String>)

    @Query("DELETE FROM student_contacts")
    suspend fun deleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PaymentTransactionEntity>>

    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    suspend fun getAll(): List<PaymentTransactionEntity>

    @Query("SELECT * FROM payments WHERE studentId = :studentId ORDER BY createdAt ASC")
    suspend fun getForStudent(studentId: String): List<PaymentTransactionEntity>

    @Query("SELECT * FROM payments WHERE idempotencyKey = :idempotencyKey LIMIT 1")
    suspend fun getByIdempotencyKey(idempotencyKey: String): PaymentTransactionEntity?

    // Append-only: never overwrite/update committed financial payments
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(payment: PaymentTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(payments: List<PaymentTransactionEntity>)

    @Query("UPDATE payments SET syncStatus = :syncStatus, serverVersion = :serverVersion WHERE id = :id")
    suspend fun markSyncStatus(id: String, syncStatus: String, serverVersion: Long)

    @Query("DELETE FROM payments")
    suspend fun deleteAllForRestoreOnly()
}

@Dao
interface PassDao {
    @Query("SELECT * FROM passes WHERE deletedAt IS NULL ORDER BY issuedAt DESC")
    fun observeAll(): Flow<List<PassEntity>>

    @Query("SELECT * FROM passes WHERE deletedAt IS NULL")
    suspend fun getAll(): List<PassEntity>

    @Query("SELECT * FROM passes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PassEntity?

    @Query("SELECT * FROM passes WHERE qrToken = :token AND deletedAt IS NULL LIMIT 1")
    suspend fun getByQrToken(token: String): PassEntity?

    @Query("SELECT * FROM passes WHERE passCode = :code AND deletedAt IS NULL LIMIT 1")
    suspend fun getByPassCode(code: String): PassEntity?

    @Query("SELECT * FROM passes WHERE studentId = :studentId AND deletedAt IS NULL ORDER BY issuedAt DESC")
    suspend fun getForStudent(studentId: String): List<PassEntity>

    @Query("SELECT * FROM passes WHERE studentId = :studentId AND status = 'ACTIVE' AND deletedAt IS NULL LIMIT 1")
    suspend fun getActiveForStudent(studentId: String): PassEntity?

    @Upsert
    suspend fun upsert(pass: PassEntity)

    @Upsert
    suspend fun upsertAll(passes: List<PassEntity>)

    @Query("UPDATE passes SET status = :newStatus, revokedBy = :actor, revokedAt = :timestamp, revokeReason = :reason, updatedAt = :timestamp WHERE studentId = :studentId AND status = 'ACTIVE'")
    suspend fun updateActiveForStudent(studentId: String, newStatus: String, actor: String?, timestamp: Long?, reason: String?)

    @Query("DELETE FROM passes")
    suspend fun deleteAll()
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance_records ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records ORDER BY timestamp DESC")
    suspend fun getAll(): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE studentId = :studentId ORDER BY timestamp DESC")
    suspend fun getForStudent(studentId: String): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE passId = :passId AND status = 'PRESENT' AND isCorrection = 0 LIMIT 1")
    suspend fun getCanonicalPresentForPass(passId: String): AttendanceRecordEntity?

    @Query("SELECT * FROM attendance_records WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getByIdempotencyKey(key: String): AttendanceRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: AttendanceRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<AttendanceRecordEntity>)

    @Query("DELETE FROM attendance_records")
    suspend fun deleteAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL ORDER BY expenseDate DESC, createdAt DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL")
    suspend fun getAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getByIdIncludingDeleted(id: String): ExpenseEntity?

    @Upsert
    suspend fun upsert(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Query("UPDATE expenses SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncStatus = :syncStatus WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAt: Long, syncStatus: String = "LOCAL_PENDING")

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}

@Dao
interface RefundDao {
    @Query("SELECT * FROM refunds ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RefundEntity>>

    @Query("SELECT * FROM refunds")
    suspend fun getAll(): List<RefundEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(refund: RefundEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(refunds: List<RefundEntity>)

    @Query("DELETE FROM refunds")
    suspend fun deleteAll()
}

@Dao
interface WhatsAppLogDao {
    @Query("SELECT * FROM whatsapp_logs ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WhatsAppLogEntity>>

    @Query("SELECT * FROM whatsapp_logs")
    suspend fun getAll(): List<WhatsAppLogEntity>

    @Query("SELECT * FROM whatsapp_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WhatsAppLogEntity?

    @Upsert
    suspend fun upsert(log: WhatsAppLogEntity)

    @Upsert
    suspend fun upsertAll(logs: List<WhatsAppLogEntity>)

    @Query("DELETE FROM whatsapp_logs")
    suspend fun deleteAll()
}

@Dao
interface ImportHistoryDao {
    @Query("SELECT * FROM import_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ImportHistoryEntity>>

    @Query("SELECT * FROM import_history")
    suspend fun getAll(): List<ImportHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: ImportHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ImportHistoryEntity>)

    @Query("DELETE FROM import_history")
    suspend fun deleteAll()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAll(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun deleteAll()
}

@Dao
interface CheckInLockDao {
    @Query("SELECT * FROM check_in_locks ORDER BY checkedInAt DESC")
    fun observeAll(): Flow<List<CheckInLockEntity>>

    @Query("SELECT * FROM check_in_locks")
    suspend fun getAll(): List<CheckInLockEntity>

    @Query("SELECT * FROM check_in_locks WHERE passId = :passId LIMIT 1")
    suspend fun getByPassId(passId: String): CheckInLockEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(lock: CheckInLockEntity): Long

    @Upsert
    suspend fun upsert(lock: CheckInLockEntity)

    @Query("DELETE FROM check_in_locks WHERE passId = :passId")
    suspend fun deleteByPassId(passId: String)

    @Query("DELETE FROM check_in_locks")
    suspend fun deleteAll()
}

@Dao
interface SyncOutboxDao {
    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status IN ('PENDING', 'ERROR')")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status IN ('PENDING', 'ERROR')")
    suspend fun getPendingCount(): Int

    @Query("SELECT * FROM sync_outbox ORDER BY createdAt DESC LIMIT 100")
    fun observeAll(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT * FROM sync_outbox WHERE status IN ('PENDING', 'ERROR') ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getPendingOrRetryable(limit: Int = 50): List<SyncOutboxEntity>

    @Upsert
    suspend fun upsert(item: SyncOutboxEntity)

    @Query("DELETE FROM sync_outbox WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM sync_outbox")
    suspend fun deleteAll()
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM synchronization_metadata WHERE `key` = :key LIMIT 1")
    fun observe(key: String = "default"): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM synchronization_metadata WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String = "default"): SyncMetadataEntity?

    @Upsert
    suspend fun upsert(meta: SyncMetadataEntity)
}

@Dao
interface DeletedRecordDao {
    @Query("SELECT * FROM deleted_records ORDER BY deletedAt DESC")
    suspend fun getAll(): List<DeletedRecordTombstoneEntity>

    @Upsert
    suspend fun upsert(tombstone: DeletedRecordTombstoneEntity)

    @Upsert
    suspend fun upsertAll(tombstones: List<DeletedRecordTombstoneEntity>)

    @Query("UPDATE deleted_records SET syncedAt = :syncedAt WHERE entityType = :entityType AND recordId = :recordId")
    suspend fun markSynced(entityType: String, recordId: String, syncedAt: Long)

    @Query("DELETE FROM deleted_records")
    suspend fun deleteAll()
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts ORDER BY detectedAt DESC")
    fun observeAll(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE status = 'OPEN' ORDER BY detectedAt DESC")
    fun observeOpen(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts")
    suspend fun getAll(): List<SyncConflictEntity>

    @Query("SELECT * FROM sync_conflicts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SyncConflictEntity?

    @Upsert
    suspend fun upsert(conflict: SyncConflictEntity)

    @Upsert
    suspend fun upsertAll(conflicts: List<SyncConflictEntity>)

    @Query("DELETE FROM sync_conflicts")
    suspend fun deleteAll()
}
