package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DefaultEventConstants
import com.example.data.local.GatherDeskDatabase
import com.example.data.model.AttendanceStatus
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.CountdownStyle
import com.example.data.model.FieldRequirement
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
import com.example.pass.PassColorTheme
import com.example.pass.PassDesignSpec
import com.example.pass.PassGuidelinesSpec
import com.example.pass.PassOrientation
import com.example.pass.PassSizePreset
import com.example.pass.PassTemplateFactory
import com.example.pass.PassTemplateId
import com.example.security.SecurityUtils
import com.example.service.BackupRestoreService
import com.example.service.BackupValidationResult
import com.example.service.CountdownStatus
import com.example.service.CurrencyUtils
import com.example.service.DateTimeUtils
import com.example.service.PassPageSide
import com.example.service.PassPdfAndImageExporter
import com.example.service.PassTemplateRenderer
import com.example.service.PhoneNormalizer
import com.example.service.QrCodeGenerator
import com.example.service.XlsxEngine
import com.example.data.model.AppModule
import com.example.ui.navigation.PrimaryNavSection
import com.example.ui.navigation.toWorkspaceDestination
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import kotlin.system.measureTimeMillis

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GatherDeskWorkflowTest {
    private lateinit var context: Context
    private lateinit var db: GatherDeskDatabase
    private lateinit var authRepo: AuthAndConfigRepository
    private lateinit var opsRepo: StudentAndOperationsRepository
    private lateinit var financeRepo: FinanceAndBackupRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GatherDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        authRepo = AuthAndConfigRepository(context, db)
        opsRepo = StudentAndOperationsRepository(context, db, authRepo)
        financeRepo = FinanceAndBackupRepository(context, db, authRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `attendee crud, duplicate phone rejection, xlsx round-trip, pass qr check-in, finance, and backup restore`() = runTest {
        authRepo.ensureSeeded()
        val cfg = db.eventConfigDao().getConfig()!!
        authRepo.updateEventConfig(
            cfg.copy(
                eventTitle = "Global Innovators Summit",
                currencyCode = "USD",
                isFreeEvent = false,
                registrationFeeMinor = 2500L,
                waCountryCode = "+1"
            )
        ).getOrThrow()

        // 1. Add attendee with Cash + Online split
        val att1 = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Clara Bennett",
                email = "clara@example.com",
                whatsappNumber = "415-555-0101",
                organization = "Northstar Tech",
                department = "Product",
                section = "Speaker",
                semester = Semester.SEM_5,
                gender = Gender.UNSPECIFIED,
                paymentMode = PaymentMode.CASH_ONLINE,
                totalAmountPaisa = CurrencyUtils.parseAmountToMinorUnits("25.50", "USD")!!,
                cashAmountPaisa = CurrencyUtils.parseAmountToMinorUnits("15.50", "USD")!!,
                onlineAmountPaisa = CurrencyUtils.parseAmountToMinorUnits("10.00", "USD")!!,
                paymentDate = "2026-04-01",
                transactionRef = "TRX-901",
                photoSourceUri = null
            )
        ).getOrThrow()
        assertEquals("+14155550101", att1.normalizedWhatsapp)
        assertEquals(2550L, att1.amountPaidPaisa)

        // Duplicate normalized phone rejected
        val dup = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Duplicate Person",
                whatsappNumber = "+1 415 555 0101",
                paymentMode = PaymentMode.CASH,
                totalAmountPaisa = 2500L,
                cashAmountPaisa = 2500L,
                onlineAmountPaisa = 0L
            )
        )
        assertTrue(dup.isFailure)

        // 2. Round-trip .xlsx generation -> parse -> validate -> transactional commit
        val xlsxBytes = XlsxEngine.toBytes(
            listOf(
                XlsxEngine.XlsxSheetData(
                    name = "Import",
                    headers = XlsxEngine.TEMPLATE_HEADERS,
                    rows = listOf(
                        listOf("Marcus Cole", "marcus@example.com", "2125550199", "Vertex Corp", "Engineer", "Attendee", "REG-02", "25.00", "25.00", "0", "Cash", "2026-04-02", "R1"),
                        listOf("Invalid Row", "bad-email", "12", "Vertex Corp", "Eng", "Attendee", "REG-03", "25.00", "", "", "Cash", "", "")
                    )
                )
            )
        )
        val parsed = XlsxEngine.parseSpreadsheet("test_attendees.xlsx", ByteArrayInputStream(xlsxBytes))
        val mapping = XlsxEngine.autoMapHeaders(parsed.headers)
        val report = XlsxEngine.validateRows(
            rows = parsed.rows,
            mapping = mapping,
            existingNormalizedNumbers = setOf(att1.normalizedWhatsapp),
            currencyCode = "USD",
            defaultCountryCode = "+1"
        )
        assertEquals(1, report.validRows.size)
        assertEquals(1, report.invalidRows.size)

        val importedCount = opsRepo.importValidatedStudents(
            fileName = parsed.fileName,
            totalRows = report.totalRows,
            validRows = report.validRows,
            invalidCount = report.invalidRows.size,
            duplicateCount = report.duplicateCount
        ).getOrThrow()
        assertEquals(1, importedCount)

        // 3. Pass minting (VIP & Standard variants) + Offline QR Check-in + Anti-Duplicate Check
        val att1Pass = opsRepo.generatePassForStudent(att1.id).getOrThrow()
        assertEquals(PassVariant.VIP.name, att1Pass.variant)
        assertEquals(PassStatus.ACTIVE.name, att1Pass.status)

        val firstScan = opsRepo.verifyAndCheckInQr(att1Pass.qrToken)
        assertTrue(firstScan is QrVerificationOutcome.ValidCheckIn)

        val secondScan = opsRepo.verifyAndCheckInQr(att1Pass.qrToken)
        assertTrue(secondScan is QrVerificationOutcome.AlreadyCheckedIn)

        // Revoked pass fails check-in with CancelledOrRevoked
        val marcus = db.studentDao().getByNormalizedWhatsapp("+12125550199")!!
        val marcusPass = opsRepo.generatePassForStudent(marcus.id).getOrThrow()
        assertEquals(PassVariant.STANDARD.name, marcusPass.variant)
        opsRepo.revokePass(marcusPass.id, "Test revocation").getOrThrow()
        val revokedOutcome = opsRepo.verifyAndCheckInQr(marcusPass.qrToken)
        assertTrue(revokedOutcome is QrVerificationOutcome.CancelledOrRevoked)
        assertFalse((revokedOutcome as QrVerificationOutcome.CancelledOrRevoked).isSuperseded)

        // 4. Financial Minor-Unit Calculations & Refund
        financeRepo.saveExpense(null, "Catering Deposit", "Catering", 1000L, "2026-04-05", "Advance").getOrThrow()
        financeRepo.issueRefund(marcus.id, 500L, "Partial fee refund", "2026-04-06", true).getOrThrow()

        val summary = financeRepo.computeFinancialSummary(
            db.studentDao().getAll(),
            db.expenseDao().getAll(),
            db.refundDao().getAll()
        )
        assertEquals(5050L, summary.totalCollectedPaisa)
        assertEquals(1000L, summary.totalExpensesPaisa)
        assertEquals(500L, summary.totalRefundsPaisa)
        assertEquals(3550L, summary.netRemainingBalancePaisa)
        assertEquals(2550L, summary.presentCollectedPaisa)
        assertEquals(2500L, summary.absentCollectedPaisa)

        // 5. Signed Backup Export, Tamper Detection, & Valid Restore with Safety Backup
        val backupJson = financeRepo.exportSignedBackup().getOrThrow()
        val tampered = backupJson.replace("Clara Bennett", "Tampered Name")
        assertTrue(financeRepo.inspectBackup(tampered) is BackupValidationResult.Invalid)

        opsRepo.deleteStudents(listOf(marcus.id)).getOrThrow()
        assertEquals(1, db.studentDao().getAll().size)

        val (restoredBundle, safetyFile) = financeRepo.restoreFromBackup(backupJson).getOrThrow()
        assertTrue(safetyFile.exists())
        assertEquals(2, restoredBundle.payload.students.size)
        assertEquals(2, db.studentDao().getAll().size)
        assertEquals(AttendanceStatus.PRESENT.name, db.studentDao().getById(att1.id)?.attendanceStatus)
    }

    @Test
    fun `12-hour and 24-hour clock formatting and international timezone countdown calculations`() = runTest {
        assertEquals("02:30 PM", DateTimeUtils.normalizeTo12HourDisplay("14:30"))
        assertEquals("12:00 AM", DateTimeUtils.normalizeTo12HourDisplay("00:00"))
        assertEquals("12:00 PM", DateTimeUtils.normalizeTo12HourDisplay("12:00"))
        assertEquals("09:05 AM", DateTimeUtils.normalizeTo12HourDisplay("9:05 am"))
        assertEquals("11:59 PM", DateTimeUtils.normalizeTo12HourDisplay("23:59"))
        assertEquals("14:30", DateTimeUtils.formatTimeForConfig("02:30 PM", use24Hour = true))

        val nyCal = Calendar.getInstance(TimeZone.getTimeZone("America/New_York")).apply {
            set(2026, Calendar.MAY, 15, 16, 45, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val formatted12 = DateTimeUtils.formatTime(nyCal.timeInMillis, "America/New_York", use24Hour = false)
        val formatted24 = DateTimeUtils.formatTime(nyCal.timeInMillis, "America/New_York", use24Hour = true)
        assertEquals("04:45 PM", formatted12)
        assertEquals("16:45", formatted24)

        authRepo.ensureSeeded()
        val tbaConfig = db.eventConfigDao().getConfig()!!
        val unconfigured = DateTimeUtils.computeCountdownSnapshot(tbaConfig, nyCal.timeInMillis)
        assertEquals(CountdownStatus.UNCONFIGURED, unconfigured.status)

        val savedCfg = authRepo.updateEventConfig(
            tbaConfig.copy(
                isDateTba = false,
                eventDate = "2026-05-15",
                startTime = "14:00",
                endTime = "06:30 PM",
                countdownTime = "02:00 PM",
                eventTimezone = "America/New_York",
                venue = "Metro Convention Center",
                venueAddress = "400 Fifth Ave, New York",
                mapsUrl = "https://maps.google.com/?q=New+York",
                countdownTitle = "Product Summit",
                countdownSubtitle = "Main Auditorium",
                isCountdownVisible = true,
                countdownStyle = CountdownStyle.COMPACT_BAR.name
            )
        ).getOrThrow()
        assertEquals("02:00 PM", savedCfg.startTime)
        assertEquals("06:30 PM", savedCfg.endTime)
        assertEquals("02:00 PM", savedCfg.countdownTime)
        assertEquals("America/New_York", savedCfg.eventTimezone)

        val targetMs = DateTimeUtils.computeTargetEpochMillis("2026-05-15", "02:00 PM", "America/New_York")!!
        val beforeMs = targetMs - ((1L * 86400L + 2L * 3600L + 3L * 60L + 4L) * 1000L)
        val upcoming = DateTimeUtils.computeCountdownSnapshot(savedCfg, beforeMs)
        assertEquals(CountdownStatus.UPCOMING, upcoming.status)
        assertEquals(1L, upcoming.days)
        assertEquals(2L, upcoming.hours)
        assertEquals(3L, upcoming.minutes)
        assertEquals(4L, upcoming.seconds)
        assertEquals(CountdownStyle.COMPACT_BAR, upcoming.style)

        val pastSnapshot = DateTimeUtils.computeCountdownSnapshot(savedCfg, targetMs + 90_000L)
        assertEquals(CountdownStatus.EVENT_DAY_LIVE, pastSnapshot.status)
        assertEquals(0L, pastSnapshot.days)
        assertEquals(0L, pastSnapshot.hours)
        assertEquals(0L, pastSnapshot.minutes)
        assertEquals(0L, pastSnapshot.seconds)

        val hiddenSnapshot = DateTimeUtils.computeCountdownSnapshot(savedCfg.copy(isCountdownVisible = false), beforeMs)
        assertEquals(CountdownStatus.HIDDEN, hiddenSnapshot.status)
    }

    @Test
    fun `room MIGRATION_1_2 preserves all existing v1 records and schema integrity`() = runTest {
        val dbFile = File(context.cacheDir, "migration_test_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        // Create authentic v1 SQLite schema & seed pre-existing v1 records
        val v1Helper = object : SQLiteOpenHelper(context, dbFile.absolutePath, null, 1) {
            override fun onCreate(sqldb: SQLiteDatabase) {
                sqldb.execSQL("""
                    CREATE TABLE organizers (
                        id TEXT NOT NULL PRIMARY KEY, fullName TEXT NOT NULL, program TEXT NOT NULL,
                        semester TEXT NOT NULL, role TEXT NOT NULL, mobile TEXT NOT NULL,
                        terminalLabel TEXT NOT NULL, avatarKey TEXT NOT NULL, passcodeHash TEXT NOT NULL,
                        passcodeSalt TEXT NOT NULL, isPasscodeSet INTEGER NOT NULL, isActive INTEGER NOT NULL,
                        permissionsJson TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE UNIQUE INDEX index_organizers_mobile ON organizers(mobile)")
                sqldb.execSQL("""
                    CREATE TABLE authorized_devices (
                        deviceId TEXT NOT NULL PRIMARY KEY, deviceName TEXT NOT NULL, organizerId TEXT NOT NULL,
                        isAuthorized INTEGER NOT NULL, authorizedBy TEXT NOT NULL, authorizedAt INTEGER NOT NULL,
                        lastSeenAt INTEGER NOT NULL,
                        FOREIGN KEY(organizerId) REFERENCES organizers(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_authorized_devices_organizerId ON authorized_devices(organizerId)")
                sqldb.execSQL("""
                    CREATE TABLE event_config (
                        id INTEGER NOT NULL PRIMARY KEY, eventTitle TEXT NOT NULL, eventDescription TEXT NOT NULL,
                        eventDate TEXT NOT NULL, isDateTba INTEGER NOT NULL, startTime TEXT NOT NULL,
                        endTime TEXT NOT NULL, venue TEXT NOT NULL, organizerAttribution TEXT NOT NULL,
                        expectedMinAttendance INTEGER, expectedMaxAttendance INTEGER,
                        antiPassbackMinutes INTEGER NOT NULL, zeroKnowledgePrivacy INTEGER NOT NULL,
                        updatedBy TEXT NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    CREATE TABLE students (
                        id TEXT NOT NULL PRIMARY KEY, fullName TEXT NOT NULL, photoUri TEXT,
                        whatsappNumber TEXT NOT NULL, normalizedWhatsapp TEXT NOT NULL, department TEXT NOT NULL,
                        section TEXT NOT NULL, semester TEXT NOT NULL, gender TEXT NOT NULL,
                        amountPaidPaisa INTEGER NOT NULL, cashAmountPaisa INTEGER NOT NULL, onlineAmountPaisa INTEGER NOT NULL,
                        paymentMode TEXT NOT NULL, paymentDate TEXT NOT NULL, transactionRef TEXT NOT NULL,
                        passStatus TEXT NOT NULL, attendanceStatus TEXT NOT NULL, checkInMethod TEXT NOT NULL,
                        checkInTimestamp INTEGER, createdBy TEXT NOT NULL, updatedBy TEXT NOT NULL,
                        createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE UNIQUE INDEX index_students_normalizedWhatsapp ON students(normalizedWhatsapp)")
                sqldb.execSQL("CREATE INDEX index_students_semester ON students(semester)")
                sqldb.execSQL("CREATE INDEX index_students_gender ON students(gender)")
                sqldb.execSQL("CREATE INDEX index_students_attendanceStatus ON students(attendanceStatus)")
                sqldb.execSQL("""
                    CREATE TABLE passes (
                        id TEXT NOT NULL PRIMARY KEY, passCode TEXT NOT NULL, qrToken TEXT NOT NULL,
                        studentId TEXT NOT NULL, variant TEXT NOT NULL, status TEXT NOT NULL,
                        issuedBy TEXT NOT NULL, issuedAt INTEGER NOT NULL, revokedBy TEXT,
                        revokedAt INTEGER, revokeReason TEXT, eventSnapshotHash TEXT NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_passes_studentId ON passes(studentId)")
                sqldb.execSQL("CREATE UNIQUE INDEX index_passes_passCode ON passes(passCode)")
                sqldb.execSQL("CREATE UNIQUE INDEX index_passes_qrToken ON passes(qrToken)")
                sqldb.execSQL("CREATE INDEX index_passes_status ON passes(status)")
                sqldb.execSQL("""
                    CREATE TABLE attendance_records (
                        id TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, passId TEXT,
                        status TEXT NOT NULL, method TEXT NOT NULL, scannedByOrganizerId TEXT NOT NULL,
                        scannedByName TEXT NOT NULL, terminalLabel TEXT NOT NULL, reasonNote TEXT NOT NULL,
                        isCorrection INTEGER NOT NULL, timestamp INTEGER NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE,
                        FOREIGN KEY(passId) REFERENCES passes(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_attendance_records_studentId ON attendance_records(studentId)")
                sqldb.execSQL("CREATE INDEX index_attendance_records_passId ON attendance_records(passId)")
                sqldb.execSQL("CREATE INDEX index_attendance_records_timestamp ON attendance_records(timestamp)")
                sqldb.execSQL("""
                    CREATE TABLE expenses (
                        id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL,
                        amountPaisa INTEGER NOT NULL, expenseDate TEXT NOT NULL, notes TEXT NOT NULL,
                        recordedBy TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_expenses_category ON expenses(category)")
                sqldb.execSQL("CREATE INDEX index_expenses_expenseDate ON expenses(expenseDate)")
                sqldb.execSQL("""
                    CREATE TABLE refunds (
                        id TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, studentNameSnapshot TEXT NOT NULL,
                        amountPaisa INTEGER NOT NULL, reason TEXT NOT NULL, refundDate TEXT NOT NULL,
                        authorizedBy TEXT NOT NULL, createdAt INTEGER NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_refunds_studentId ON refunds(studentId)")
                sqldb.execSQL("CREATE INDEX index_refunds_refundDate ON refunds(refundDate)")
                sqldb.execSQL("""
                    CREATE TABLE whatsapp_logs (
                        id TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, passId TEXT,
                        recipientName TEXT NOT NULL, normalizedWhatsapp TEXT NOT NULL, messageBody TEXT NOT NULL,
                        status TEXT NOT NULL, attemptCount INTEGER NOT NULL, lastError TEXT,
                        updatedBy TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE,
                        FOREIGN KEY(passId) REFERENCES passes(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_studentId ON whatsapp_logs(studentId)")
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_passId ON whatsapp_logs(passId)")
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_status ON whatsapp_logs(status)")
                sqldb.execSQL("""
                    CREATE TABLE import_history (
                        id TEXT NOT NULL PRIMARY KEY, fileName TEXT NOT NULL, totalRows INTEGER NOT NULL,
                        validRows INTEGER NOT NULL, invalidRows INTEGER NOT NULL, duplicateRows INTEGER NOT NULL,
                        importedBy TEXT NOT NULL, summaryJson TEXT NOT NULL, timestamp INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_import_history_timestamp ON import_history(timestamp)")
                sqldb.execSQL("""
                    CREATE TABLE audit_logs (
                        id TEXT NOT NULL PRIMARY KEY, actorId TEXT NOT NULL, actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL, action TEXT NOT NULL, module TEXT NOT NULL,
                        targetId TEXT, details TEXT NOT NULL, timestamp INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_audit_logs_timestamp ON audit_logs(timestamp)")
                sqldb.execSQL("CREATE INDEX index_audit_logs_module ON audit_logs(module)")

                // Insert pre-existing v1 rows
                sqldb.execSQL("""
                    INSERT INTO organizers VALUES (
                        'org_samad', 'Muhammad Abdul Samad Tariq', 'BS Artificial Intelligence', '3rd Semester',
                        'SUPER_ADMIN', '+92 3006634470', 'Terminal A', 'samad', 'hash1', 'salt1', 1, 1, '{}', 1000, 1000
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO event_config VALUES (
                        1, 'Your Event Name', 'Legacy description', '2026-06-10', 0, '03:00 PM', '07:00 PM',
                        'Main Lawn', 'Your Organization', 100, 200, 180, 1, 'Samad', 1000
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO students VALUES (
                        'stu_1', 'Hamza Tariq', NULL, '03009876543', '+923009876543', 'BS AI', 'A', 'SEM_3', 'MALE',
                        300000, 300000, 0, 'CASH', '2026-04-01', 'REF1', 'ACTIVE', 'PENDING', 'NONE', NULL,
                        'Samad', 'Samad', 1000, 1000
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO passes VALUES (
                        'pass_1', 'GD26-1001-ABCD', 'TOKEN_V1', 'stu_1', 'GENTLEMEN', 'ACTIVE',
                        'Samad', 1000, NULL, NULL, NULL, 'HASH1'
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO expenses VALUES (
                        'exp_1', 'Sound System', 'Sound & Lighting', 1500000, '2026-04-02', 'Stage audio', 'Samad', 1000, 1000
                    )
                """.trimIndent())
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        // Also seed a PRESENT student with an ACTIVE pass in v1 to verify check_in_locks backfill across v1 -> v2 -> v3
        v1Helper.writableDatabase.use { sqldb ->
            sqldb.execSQL("""
                INSERT INTO students VALUES (
                    'stu_present', 'Present Legacy Student', NULL, '03007778899', '+923007778899', 'BS AI', 'A', 'SEM_3', 'FEMALE',
                    250000, 250000, 0, 'CASH', '2026-04-01', 'REF2', 'ACTIVE', 'PRESENT', 'QR_SCAN', 5000,
                    'Samad', 'Samad', 1000, 1000
                )
            """.trimIndent())
            sqldb.execSQL("""
                INSERT INTO passes VALUES (
                    'pass_present', 'GD26-2002-WXYZ', 'TOKEN_V1_PRESENT', 'stu_present', 'LADIES', 'ACTIVE',
                    'Samad', 1000, NULL, NULL, NULL, 'HASH2'
                )
            """.trimIndent())
        }
        v1Helper.close()

        // Open using Room v5 with MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, and MIGRATION_4_5 and verify schema validation & preserved data
        val migratedDb = Room.databaseBuilder(context, GatherDeskDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
                GatherDeskDatabase.MIGRATION_1_2,
                GatherDeskDatabase.MIGRATION_2_3,
                GatherDeskDatabase.MIGRATION_3_4,
                GatherDeskDatabase.MIGRATION_4_5,
                GatherDeskDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val migratedConfig = migratedDb.eventConfigDao().getConfig()
            assertNotNull(migratedConfig)
            assertEquals("Main Lawn", migratedConfig!!.venue)
            assertEquals("03:00 PM", migratedConfig.startTime)
            assertEquals("Asia/Karachi", migratedConfig.eventTimezone)
            assertEquals("EVENT-001", migratedConfig.eventIdKey)
            assertEquals("+92", migratedConfig.waCountryCode)
            assertEquals("gt2026-riuf-shared", migratedConfig.cloudWorkspaceId)
            assertTrue(migratedConfig.isCountdownVisible)
            assertTrue(migratedConfig.animationsEnabled)

            val students = migratedDb.studentDao().getAll()
            assertEquals(2, students.size)
            assertTrue(students.any { it.fullName == "Hamza Tariq" && it.amountPaidPaisa == 300000L })

            val passes = migratedDb.passDao().getAll()
            assertEquals(2, passes.size)
            assertEquals("EVENT-001", passes.first().eventIdKey)

            val backfilledLock = migratedDb.checkInLockDao().getByPassId("pass_present")
            assertNotNull(backfilledLock)
            assertEquals("stu_present", backfilledLock!!.studentId)
            assertEquals("CHECKED_IN", backfilledLock.status)

            val expenses = migratedDb.expenseDao().getAll()
            assertEquals(1, expenses.size)
            assertEquals(1500000L, expenses.first().amountPaisa)

            // Verify v4 tables backfilled from v1 -> v4 chain
            val payments = migratedDb.paymentDao().getAll()
            assertEquals(2, payments.size)
            assertEquals(550000L, payments.sumOf { it.amountPaisa })
            assertEquals(2, migratedDb.studentContactDao().getAll().size)
            assertEquals(1, migratedDb.eventDao().getAll().size)
            assertNotNull(migratedDb.syncMetadataDao().get())
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `room MIGRATION_3_4 non-destructively preserves v3 records and backfills payments and contacts`() = runTest {
        val dbFile = File(context.cacheDir, "migration_v3_v4_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        val v3Helper = object : SQLiteOpenHelper(context, dbFile.absolutePath, null, 3) {
            override fun onCreate(sqldb: SQLiteDatabase) {
                sqldb.execSQL("""
                    CREATE TABLE organizers (
                        id TEXT NOT NULL PRIMARY KEY, fullName TEXT NOT NULL, program TEXT NOT NULL,
                        semester TEXT NOT NULL, role TEXT NOT NULL, mobile TEXT NOT NULL,
                        terminalLabel TEXT NOT NULL, avatarKey TEXT NOT NULL, passcodeHash TEXT NOT NULL,
                        passcodeSalt TEXT NOT NULL, isPasscodeSet INTEGER NOT NULL, isActive INTEGER NOT NULL,
                        permissionsJson TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE UNIQUE INDEX index_organizers_mobile ON organizers(mobile)")
                sqldb.execSQL("""
                    CREATE TABLE authorized_devices (
                        deviceId TEXT NOT NULL PRIMARY KEY, deviceName TEXT NOT NULL, organizerId TEXT NOT NULL,
                        isAuthorized INTEGER NOT NULL, authorizedBy TEXT NOT NULL, authorizedAt INTEGER NOT NULL,
                        lastSeenAt INTEGER NOT NULL,
                        FOREIGN KEY(organizerId) REFERENCES organizers(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_authorized_devices_organizerId ON authorized_devices(organizerId)")
                sqldb.execSQL("""
                    CREATE TABLE event_config (
                        id INTEGER NOT NULL PRIMARY KEY, eventTitle TEXT NOT NULL, eventDescription TEXT NOT NULL,
                        eventDate TEXT NOT NULL, isDateTba INTEGER NOT NULL, startTime TEXT NOT NULL,
                        endTime TEXT NOT NULL, venue TEXT NOT NULL, organizerAttribution TEXT NOT NULL,
                        expectedMinAttendance INTEGER, expectedMaxAttendance INTEGER,
                        antiPassbackMinutes INTEGER NOT NULL, zeroKnowledgePrivacy INTEGER NOT NULL,
                        updatedBy TEXT NOT NULL, updatedAt INTEGER NOT NULL,
                        venueAddress TEXT NOT NULL, mapsUrl TEXT NOT NULL, eventTimezone TEXT NOT NULL,
                        countdownTitle TEXT NOT NULL, countdownSubtitle TEXT NOT NULL, countdownTime TEXT NOT NULL,
                        isCountdownVisible INTEGER NOT NULL, countdownStyle TEXT NOT NULL, animationsEnabled INTEGER NOT NULL,
                        eventIdKey TEXT NOT NULL, waCountryCode TEXT NOT NULL, waOrganizerName TEXT NOT NULL,
                        waOrganizerPhone TEXT NOT NULL, waInviteTemplate TEXT NOT NULL, waReminderTemplate TEXT NOT NULL,
                        waPassTemplate TEXT NOT NULL, waCloudApiEnabled INTEGER NOT NULL, waPhoneNumberId TEXT NOT NULL,
                        waBusinessEndpointUrl TEXT NOT NULL, cloudWorkspaceId TEXT NOT NULL, lastCloudSyncAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    CREATE TABLE students (
                        id TEXT NOT NULL PRIMARY KEY, fullName TEXT NOT NULL, photoUri TEXT,
                        whatsappNumber TEXT NOT NULL, normalizedWhatsapp TEXT NOT NULL, department TEXT NOT NULL,
                        section TEXT NOT NULL, semester TEXT NOT NULL, gender TEXT NOT NULL,
                        amountPaidPaisa INTEGER NOT NULL, cashAmountPaisa INTEGER NOT NULL, onlineAmountPaisa INTEGER NOT NULL,
                        paymentMode TEXT NOT NULL, paymentDate TEXT NOT NULL, transactionRef TEXT NOT NULL,
                        passStatus TEXT NOT NULL, attendanceStatus TEXT NOT NULL, checkInMethod TEXT NOT NULL,
                        checkInTimestamp INTEGER, createdBy TEXT NOT NULL, updatedBy TEXT NOT NULL,
                        createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE UNIQUE INDEX index_students_normalizedWhatsapp ON students(normalizedWhatsapp)")
                sqldb.execSQL("CREATE INDEX index_students_semester ON students(semester)")
                sqldb.execSQL("CREATE INDEX index_students_gender ON students(gender)")
                sqldb.execSQL("CREATE INDEX index_students_attendanceStatus ON students(attendanceStatus)")
                sqldb.execSQL("CREATE INDEX index_students_updatedAt ON students(updatedAt)")
                sqldb.execSQL("""
                    CREATE TABLE passes (
                        id TEXT NOT NULL PRIMARY KEY, passCode TEXT NOT NULL, qrToken TEXT NOT NULL,
                        studentId TEXT NOT NULL, variant TEXT NOT NULL, status TEXT NOT NULL,
                        issuedBy TEXT NOT NULL, issuedAt INTEGER NOT NULL, revokedBy TEXT,
                        revokedAt INTEGER, revokeReason TEXT, eventSnapshotHash TEXT NOT NULL,
                        eventIdKey TEXT NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_passes_studentId ON passes(studentId)")
                sqldb.execSQL("CREATE UNIQUE INDEX index_passes_passCode ON passes(passCode)")
                sqldb.execSQL("CREATE UNIQUE INDEX index_passes_qrToken ON passes(qrToken)")
                sqldb.execSQL("CREATE INDEX index_passes_status ON passes(status)")
                sqldb.execSQL("CREATE INDEX index_passes_studentId_status ON passes(studentId, status)")
                sqldb.execSQL("""
                    CREATE TABLE attendance_records (
                        id TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, passId TEXT,
                        status TEXT NOT NULL, method TEXT NOT NULL, scannedByOrganizerId TEXT NOT NULL,
                        scannedByName TEXT NOT NULL, terminalLabel TEXT NOT NULL, reasonNote TEXT NOT NULL,
                        isCorrection INTEGER NOT NULL, timestamp INTEGER NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE,
                        FOREIGN KEY(passId) REFERENCES passes(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_attendance_records_studentId ON attendance_records(studentId)")
                sqldb.execSQL("CREATE INDEX index_attendance_records_passId ON attendance_records(passId)")
                sqldb.execSQL("CREATE INDEX index_attendance_records_timestamp ON attendance_records(timestamp)")
                sqldb.execSQL("CREATE INDEX index_attendance_records_studentId_timestamp ON attendance_records(studentId, timestamp)")
                sqldb.execSQL("""
                    CREATE TABLE expenses (
                        id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL,
                        amountPaisa INTEGER NOT NULL, expenseDate TEXT NOT NULL, notes TEXT NOT NULL,
                        recordedBy TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_expenses_category ON expenses(category)")
                sqldb.execSQL("CREATE INDEX index_expenses_expenseDate ON expenses(expenseDate)")
                sqldb.execSQL("""
                    CREATE TABLE refunds (
                        id TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, studentNameSnapshot TEXT NOT NULL,
                        amountPaisa INTEGER NOT NULL, reason TEXT NOT NULL, refundDate TEXT NOT NULL,
                        authorizedBy TEXT NOT NULL, createdAt INTEGER NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_refunds_studentId ON refunds(studentId)")
                sqldb.execSQL("CREATE INDEX index_refunds_refundDate ON refunds(refundDate)")
                sqldb.execSQL("""
                    CREATE TABLE whatsapp_logs (
                        id TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, passId TEXT,
                        recipientName TEXT NOT NULL, normalizedWhatsapp TEXT NOT NULL, messageBody TEXT NOT NULL,
                        status TEXT NOT NULL, attemptCount INTEGER NOT NULL, lastError TEXT,
                        updatedBy TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                        templateType TEXT NOT NULL,
                        FOREIGN KEY(studentId) REFERENCES students(id) ON DELETE CASCADE,
                        FOREIGN KEY(passId) REFERENCES passes(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_studentId ON whatsapp_logs(studentId)")
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_passId ON whatsapp_logs(passId)")
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_status ON whatsapp_logs(status)")
                sqldb.execSQL("CREATE INDEX index_whatsapp_logs_studentId_status ON whatsapp_logs(studentId, status)")
                sqldb.execSQL("""
                    CREATE TABLE import_history (
                        id TEXT NOT NULL PRIMARY KEY, fileName TEXT NOT NULL, totalRows INTEGER NOT NULL,
                        validRows INTEGER NOT NULL, invalidRows INTEGER NOT NULL, duplicateRows INTEGER NOT NULL,
                        importedBy TEXT NOT NULL, summaryJson TEXT NOT NULL, timestamp INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_import_history_timestamp ON import_history(timestamp)")
                sqldb.execSQL("""
                    CREATE TABLE audit_logs (
                        id TEXT NOT NULL PRIMARY KEY, actorId TEXT NOT NULL, actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL, action TEXT NOT NULL, module TEXT NOT NULL,
                        targetId TEXT, details TEXT NOT NULL, timestamp INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_audit_logs_timestamp ON audit_logs(timestamp)")
                sqldb.execSQL("CREATE INDEX index_audit_logs_module ON audit_logs(module)")
                sqldb.execSQL("""
                    CREATE TABLE check_in_locks (
                        passId TEXT NOT NULL PRIMARY KEY, studentId TEXT NOT NULL, passCode TEXT NOT NULL,
                        eventIdKey TEXT NOT NULL, terminalId TEXT NOT NULL, checkedInBy TEXT NOT NULL,
                        checkedInAt INTEGER NOT NULL, status TEXT NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_check_in_locks_studentId ON check_in_locks(studentId)")
                sqldb.execSQL("CREATE INDEX index_check_in_locks_eventIdKey ON check_in_locks(eventIdKey)")
                sqldb.execSQL("""
                    CREATE TABLE sync_outbox (
                        id TEXT NOT NULL PRIMARY KEY, entityType TEXT NOT NULL, entityId TEXT NOT NULL,
                        operation TEXT NOT NULL, payloadJson TEXT NOT NULL, status TEXT NOT NULL,
                        attemptCount INTEGER NOT NULL, lastError TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                sqldb.execSQL("CREATE INDEX index_sync_outbox_status ON sync_outbox(status)")
                sqldb.execSQL("CREATE INDEX index_sync_outbox_entityType ON sync_outbox(entityType)")
                sqldb.execSQL("CREATE INDEX index_sync_outbox_createdAt ON sync_outbox(createdAt)")

                sqldb.execSQL("""
                    INSERT INTO organizers VALUES (
                        'org_samad', 'Muhammad Abdul Samad Tariq', 'BS Artificial Intelligence', '3rd Semester',
                        'SUPER_ADMIN', '+92 3006634470', 'Terminal A', 'samad', 'hash_s', 'salt_s', 1, 1, '{}', 100, 100
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO event_config VALUES (
                        1, 'Your Event Name', 'Desc', '2026-06-10', 0, '02:00 PM', '06:00 PM',
                        'RIUF Lawn', 'Your Organization', 100, 200, 180, 1, 'Samad', 500,
                        'Jaranwala Road', '', 'Asia/Karachi', 'Countdown', 'AI Dept', '02:00 PM', 1, 'EXECUTIVE_GRID', 1,
                        'EVENT-001', '+92', 'Samad', '+92 3006634470', '', '', '', 0, '', '', 'gt2026-riuf-shared', 0
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO students VALUES (
                        'stu_v3', 'Ayesha Siddiqui', NULL, '03005556677', '+923005556677', 'BS AI', 'A', 'SEM_3', 'FEMALE',
                        350000, 150000, 200000, 'CASH_ONLINE', '2026-04-10', 'TRX-V3', 'ACTIVE', 'PRESENT', 'QR_SCAN', 9000,
                        'Samad', 'Samad', 2000, 9000
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO passes VALUES (
                        'pass_v3', 'GD26-0001-V3', 'GD26.V3TOKEN', 'stu_v3', 'LADIES', 'ACTIVE',
                        'Samad', 3000, NULL, NULL, NULL, 'HASHV3', 'EVENT-001'
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO check_in_locks VALUES (
                        'pass_v3', 'stu_v3', 'GD26-0001-V3', 'EVENT-001', 'Terminal A', 'Samad', 9000, 'CHECKED_IN'
                    )
                """.trimIndent())
                sqldb.execSQL("""
                    INSERT INTO expenses VALUES (
                        'exp_v3', 'Lighting Setup', 'Sound & Lighting', 800000, '2026-04-11', 'Stage', 'Samad', 4000, 4000
                    )
                """.trimIndent())
            }
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v3Helper.writableDatabase.close()
        v3Helper.close()

        val migratedV4 = Room.databaseBuilder(context, GatherDeskDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
                GatherDeskDatabase.MIGRATION_3_4,
                GatherDeskDatabase.MIGRATION_4_5,
                GatherDeskDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val student = migratedV4.studentDao().getById("stu_v3")
            assertNotNull(student)
            assertEquals("Ayesha Siddiqui", student!!.fullName)
            assertEquals(350000L, student.amountPaidPaisa)
            assertEquals(com.example.data.local.DefaultEventConstants.DEFAULT_EVENT_UUID, student.eventId)

            val backfilledPayments = migratedV4.paymentDao().getForStudent("stu_v3")
            assertEquals(1, backfilledPayments.size)
            assertEquals(350000L, backfilledPayments.first().amountPaisa)
            assertEquals(150000L, backfilledPayments.first().cashAmountPaisa)
            assertEquals(200000L, backfilledPayments.first().onlineAmountPaisa)

            val contacts = migratedV4.studentContactDao().getAll()
            assertEquals(1, contacts.size)
            assertEquals("+923005556677", contacts.first().normalizedWhatsapp)

            assertEquals(1, migratedV4.passDao().getAll().size)
            assertEquals(1, migratedV4.expenseDao().getAll().size)
            assertNotNull(migratedV4.checkInLockDao().getByPassId("pass_v3"))
            assertEquals(1, migratedV4.eventDao().getAll().size)
            assertNotNull(migratedV4.syncMetadataDao().get())
        } finally {
            migratedV4.close()
            dbFile.delete()
        }
    }

    @Test
    fun `v1 backup json without v2 fields restores cleanly into v2 database`() = runTest {
        val payloadJson = """
            {
              "organizers":[{"id":"org_samad","fullName":"Muhammad Abdul Samad Tariq","program":"BS AI","semester":"3rd Semester","role":"SUPER_ADMIN","mobile":"+92 3006634470","terminalLabel":"Terminal A","avatarKey":"samad","passcodeHash":"h","passcodeSalt":"s","isPasscodeSet":true,"isActive":true,"permissionsJson":"{}","createdAt":100,"updatedAt":100}],
              "authorizedDevices":[],
              "eventConfig":{"id":1,"eventTitle":"Your Event Name","eventDescription":"V1 Event","eventDate":"2026-05-20","isDateTba":false,"startTime":"02:00 PM","endTime":"06:00 PM","venue":"Campus Lawn","organizerAttribution":"Your Organization","expectedMinAttendance":50,"expectedMaxAttendance":150,"antiPassbackMinutes":180,"zeroKnowledgePrivacy":true,"updatedBy":"Samad","updatedAt":100},
              "students":[],
              "passes":[],
              "attendanceRecords":[],
              "expenses":[],
              "refunds":[],
              "whatsAppLogs":[],
              "importHistory":[],
              "auditLogs":[]
            }
        """.trimIndent().replace("\n", "").replace("  ", "")

        // Decode with BackupRestoreService serializer defaults and re-sign canonically
        authRepo.ensureSeeded()
        val jsonFmt = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
        val parsedPayload = jsonFmt.decodeFromString<com.example.service.BackupPayload>(payloadJson)
        val parsedCfg = requireNotNull(parsedPayload.eventConfig)
        assertEquals("", parsedCfg.eventTimezone)
        assertTrue(com.example.service.DateTimeUtils.resolveTimeZone(parsedCfg.eventTimezone).id.isNotBlank())
        assertTrue(parsedCfg.isCountdownVisible)

        val canonicalChecksum = SecurityUtils.sha256Hex(
            jsonFmt.encodeToString(com.example.service.BackupPayload.serializer(), parsedPayload)
        )
        val signedBundle = """
            {"app":"GatherDesk","schemaVersion":1,"exportedAt":100,"exportedBy":"Samad","sha256Checksum":"$canonicalChecksum","payload":$payloadJson}
        """.trimIndent()
        val validation = BackupRestoreService.validateBackupJson(signedBundle)
        assertTrue(validation is BackupValidationResult.Valid)

        val restored = financeRepo.restoreFromBackup(signedBundle).getOrThrow()
        assertEquals("Campus Lawn", restored.first.payload.eventConfig?.venue)
    }

    @Test
    fun `performance benchmark for 500-row excel ingestion, query aggregation, and qr cache`() = runTest {
        val seedMs = measureTimeMillis {
            GatherDeskDatabase.seedInitialStructure(db)
        }
        authRepo.ensureSeeded()

        // Generate 500 synthetic spreadsheet rows for throughput benchmark
        val rows = (1..500).map { idx ->
            val phone = "+1415" + (5550000 + idx).toString()
            listOf(
                "Attendee $idx",
                "attendee$idx@example.com",
                phone,
                "Company $idx",
                "Engineering",
                "Track ${(idx % 4) + 1}",
                "REG-$idx",
                "25.00",
                "25.00",
                "0",
                "Cash",
                "2026-04-15",
                "TX$idx"
            )
        }
        val xlsxBytes = XlsxEngine.toBytes(
            listOf(XlsxEngine.XlsxSheetData("Bench", XlsxEngine.TEMPLATE_HEADERS, rows))
        )

        var parsedCount = 0
        val parseAndValidateMs = measureTimeMillis {
            val parsed = XlsxEngine.parseSpreadsheet("bench_500.xlsx", ByteArrayInputStream(xlsxBytes))
            val map = XlsxEngine.autoMapHeaders(parsed.headers)
            val rep = XlsxEngine.validateRows(parsed.rows, map, emptySet(), currencyCode = "USD", defaultCountryCode = "+1")
            parsedCount = rep.validRows.size
            opsRepo.importValidatedStudents(parsed.fileName, rep.totalRows, rep.validRows, rep.invalidRows.size, rep.duplicateCount).getOrThrow()
        }
        assertEquals(500, parsedCount)

        val queryAndAggregateMs = measureTimeMillis {
            val all = db.studentDao().getAll()
            val fin = financeRepo.computeFinancialSummary(all, emptyList(), emptyList())
            assertEquals(500, all.size)
            assertEquals(500L * 2500L, fin.totalCollectedPaisa)
        }

        val qrColdMs = measureTimeMillis {
            val bmp = QrCodeGenerator.generateQrBitmap("GD-BENCHMARK-TOKEN", 512)
            assertEquals(512, bmp.width)
        }
        val qrWarmCacheMs = measureTimeMillis {
            val bmp = QrCodeGenerator.generateQrBitmap("GD-BENCHMARK-TOKEN", 512)
            assertEquals(512, bmp.width)
        }

        println("[BENCHMARK] seedMs=$seedMs parseValidateInsert500Ms=$parseAndValidateMs queryAggregate500Ms=$queryAndAggregateMs qrColdMs=$qrColdMs qrWarmCacheMs=$qrWarmCacheMs")
        assertTrue(qrWarmCacheMs <= qrColdMs + 5L)
    }

    @Test
    fun `phone normalizer handles international formats with configurable country code`() {
        assertEquals("+14155550199", PhoneNormalizer.normalize("(415) 555-0199", "+1"))
        assertEquals("+447700900123", PhoneNormalizer.normalize("07700 900123", "+44"))
        assertEquals("+923006634470", PhoneNormalizer.normalize("0300-6634470", "+92"))
        assertEquals("+4915123456789", PhoneNormalizer.normalize("+49 151 23456789", "+1"))
        assertFalse(PhoneNormalizer.normalize("12345", "+1") != null)
    }

    @Test
    fun `all 7 qr verification outcomes and check-in lock release behavior work deterministically`() = runTest {
        authRepo.ensureSeeded()

        // 1. InvalidQrFormat
        assertTrue(opsRepo.verifyAndCheckInQr("") is QrVerificationOutcome.InvalidQrFormat)
        assertTrue(opsRepo.verifyAndCheckInQr("abc") is QrVerificationOutcome.InvalidQrFormat)

        // 2. PassNotFound
        assertTrue(opsRepo.verifyAndCheckInQr("GD-DOES-NOT-EXIST") is QrVerificationOutcome.PassNotFound)

        // Create attendee & mint initial pass
        val attendee = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Zara Reed",
                email = "zara@example.com",
                whatsappNumber = "+12025550122",
                organization = "Summit Co",
                department = "Design",
                section = "A",
                semester = Semester.SEM_3,
                gender = Gender.UNSPECIFIED,
                paymentMode = PaymentMode.ONLINE,
                totalAmountPaisa = 5000L,
                cashAmountPaisa = 0L,
                onlineAmountPaisa = 5000L,
                paymentDate = "2026-04-10",
                transactionRef = "TX-ZARA",
                photoSourceUri = null
            )
        ).getOrThrow()

        val firstPass = opsRepo.generatePassForStudent(attendee.id).getOrThrow()
        // Re-mint pass so firstPass becomes SUPERSEDED
        val activePass = opsRepo.generatePassForStudent(attendee.id, allowRegenerate = true).getOrThrow()

        // 3. CancelledOrRevoked (superseded)
        val supersededOutcome = opsRepo.verifyAndCheckInQr(firstPass.qrToken)
        assertTrue(supersededOutcome is QrVerificationOutcome.CancelledOrRevoked)
        assertTrue((supersededOutcome as QrVerificationOutcome.CancelledOrRevoked).isSuperseded)

        // 4. WrongEvent (when eventConfig.eventIdKey changes after minting)
        val currentCfg = db.eventConfigDao().getConfig()!!
        authRepo.updateEventConfig(currentCfg.copy(eventIdKey = "DIFFERENT-EVENT-2027")).getOrThrow()
        val wrongEventOutcome = opsRepo.verifyAndCheckInQr(activePass.qrToken)
        assertTrue(wrongEventOutcome is QrVerificationOutcome.WrongEvent)
        // Restore matching eventIdKey
        authRepo.updateEventConfig(currentCfg.copy(eventIdKey = DefaultEventConstants.DEFAULT_EVENT_KEY)).getOrThrow()

        // 5. ValidCheckIn
        val validOutcome = opsRepo.verifyAndCheckInQr(activePass.qrToken)
        assertTrue(validOutcome is QrVerificationOutcome.ValidCheckIn)
        assertNotNull(db.checkInLockDao().getByPassId(activePass.id))

        // 6. AlreadyCheckedIn
        val dupOutcome = opsRepo.verifyAndCheckInQr(activePass.qrToken)
        assertTrue(dupOutcome is QrVerificationOutcome.AlreadyCheckedIn)

        // Correction reverts attendee to PENDING and clears local check-in lock so pass can re-scan
        opsRepo.manualCheckInOrCorrect(attendee.id, AttendanceStatus.PENDING, "Test re-entry").getOrThrow()
        assertEquals(null, db.checkInLockDao().getByPassId(activePass.id))
        assertTrue(opsRepo.verifyAndCheckInQr(activePass.qrToken) is QrVerificationOutcome.ValidCheckIn)

        // 7. VerificationUnavailable when database ledger cannot be queried
        val brokenDb = Room.inMemoryDatabaseBuilder(context, GatherDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        brokenDb.openHelper.writableDatabase.execSQL("DROP TABLE passes")
        val brokenOpsRepo = StudentAndOperationsRepository(context, brokenDb, authRepo)
        val unavailable = brokenOpsRepo.verifyAndCheckInQr(activePass.qrToken)
        assertTrue(unavailable is QrVerificationOutcome.VerificationUnavailable)
        brokenDb.openHelper.writableDatabase.close()
    }

    @Test
    fun `whatsapp dispatch statuses, pass rendering themes, png and duplex pdf exports behave accurately`() = runTest {
        authRepo.ensureSeeded()

        val vipAttendee = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Sofia Patel",
                email = "sofia@example.com",
                whatsappNumber = "+44 7700 900456",
                organization = "CloudScale Ltd",
                department = "Keynote Speaker",
                section = "VIP",
                semester = Semester.SEM_5,
                gender = Gender.UNSPECIFIED,
                paymentMode = PaymentMode.ONLINE,
                totalAmountPaisa = 15000L,
                cashAmountPaisa = 0L,
                onlineAmountPaisa = 15000L,
                paymentDate = "2026-06-01",
                transactionRef = "INV-101"
            )
        ).getOrThrow()
        val vipPass = opsRepo.generatePassForStudent(vipAttendee.id, variantOverride = PassVariant.VIP).getOrThrow()

        val standardAttendee = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Liam O'Connor",
                email = "liam@example.com",
                whatsappNumber = "+1 415 555 0177",
                organization = "OpenSource Guild",
                department = "Developer",
                section = "General",
                semester = Semester.GENERAL,
                gender = Gender.UNSPECIFIED,
                paymentMode = PaymentMode.CASH,
                totalAmountPaisa = 5000L,
                cashAmountPaisa = 5000L,
                onlineAmountPaisa = 0L
            )
        ).getOrThrow()
        val stdPass = opsRepo.generatePassForStudent(standardAttendee.id, variantOverride = PassVariant.STANDARD).getOrThrow()

        val ivorySpec = PassTemplateFactory.createDefaultSpec(
            templateId = PassTemplateId.PREMIUM_EVENT_TICKET,
            orientation = PassOrientation.HORIZONTAL,
            theme = PassColorTheme.IVORY_GOLD
        )
        val navySpec = ivorySpec.copy(theme = PassColorTheme.NAVY_GOLD)
        val cfg = db.eventConfigDao().getConfig()!!.copy(
            eventTitle = "International DevConf",
            currencyCode = "USD",
            isFreeEvent = false,
            registrationFeeMinor = 5000L,
            venue = "ExCeL London",
            passDesignJson = PassDesignSpec.toJson(ivorySpec)
        )
        authRepo.updateEventConfig(cfg).getOrThrow()

        val ivoryFront = PassPdfAndImageExporter.renderPassFrontBitmap(context, vipAttendee, vipPass, cfg, ivorySpec)
        val ivoryBack = PassPdfAndImageExporter.renderPassBackBitmap(context, vipPass, cfg, ivorySpec)
        val navyFront = PassPdfAndImageExporter.renderPassFrontBitmap(context, standardAttendee, stdPass, cfg, navySpec)

        assertEquals(2160, ivoryFront.width)
        assertEquals(900, ivoryFront.height)
        assertEquals(ivoryFront.width, ivoryBack.width)
        assertEquals(ivoryFront.height, ivoryBack.height)
        assertEquals(android.graphics.Color.parseColor("#F8F6F1"), ivoryFront.getPixel(5, 5))
        assertEquals(android.graphics.Color.parseColor("#0F172A"), navyFront.getPixel(5, 5))

        // Verify ZXing decodes QR inside rendered passes using audited QR box
        fun decodeQrFromPassBitmap(bmp: android.graphics.Bitmap, passSpec: PassDesignSpec, stu: com.example.data.local.StudentEntity, pass: com.example.data.local.PassEntity): String {
            val audit = PassTemplateRenderer.auditPassLayout(context, stu, pass, cfg, passSpec)
            val qrBounds = audit.qrBox!!
            val scale = PassPdfAndImageExporter.PRINT_SCALE
            val cropLeft = (qrBounds.left * scale).toInt()
            val cropTop = (qrBounds.top * scale).toInt()
            val cropWidth = (qrBounds.width() * scale).toInt()
            val cropHeight = (qrBounds.height() * scale).toInt()
            val qrCrop = android.graphics.Bitmap.createBitmap(bmp, cropLeft, cropTop, cropWidth, cropHeight)
            val pixels = IntArray(qrCrop.width * qrCrop.height)
            qrCrop.getPixels(pixels, 0, qrCrop.width, 0, 0, qrCrop.width, qrCrop.height)
            val source = RGBLuminanceSource(qrCrop.width, qrCrop.height, pixels)
            return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        }
        assertEquals(vipPass.qrToken, decodeQrFromPassBitmap(ivoryFront, ivorySpec, vipAttendee, vipPass))
        assertEquals(stdPass.qrToken, decodeQrFromPassBitmap(navyFront, navySpec, standardAttendee, stdPass))

        val frontPng = PassPdfAndImageExporter.exportPassPng(context, vipAttendee, vipPass, cfg, isBack = false)
        val backPng = PassPdfAndImageExporter.exportPassPng(context, vipAttendee, vipPass, cfg, isBack = true)
        assertTrue(frontPng.exists() && frontPng.length() > 1024L)
        assertTrue(backPng.exists() && backPng.length() > 1024L)
        assertTrue(frontPng.name.endsWith("_PASS.png"))
        assertTrue(backPng.name.endsWith("_BACK.png"))
        frontPng.delete()
        backPng.delete()

        val duplexPlan = PassPdfAndImageExporter.buildDuplexPdfPagePlan(
            listOf(vipAttendee to vipPass, standardAttendee to stdPass),
            cfg
        )
        assertEquals(4, duplexPlan.size)
        assertEquals(
            listOf(PassPageSide.PASS, PassPageSide.GUIDELINES, PassPageSide.PASS, PassPageSide.GUIDELINES),
            duplexPlan.map { it.side }
        )

        val inviteQueued = opsRepo.queueWhatsAppDispatch(listOf(vipAttendee.id), WhatsAppTemplateType.INVITATION).getOrThrow()
        assertEquals(1, inviteQueued)
        val log = db.whatsAppLogDao().getAll().first()
        assertEquals(WhatsAppDeliveryStatus.PREPARED.name, log.status)
        assertEquals(WhatsAppTemplateType.INVITATION.name, log.templateType)
        assertTrue(log.messageBody.contains("Sofia Patel"))

        val edited = opsRepo.updateWhatsAppMessage(log.id, "Custom updated invite for Sofia").getOrThrow()
        assertEquals("Custom updated invite for Sofia", edited.messageBody)

        val cloudAttempt = opsRepo.sendViaWhatsAppCloudApi(log.id, "dummy-token")
        assertTrue(cloudAttempt.isFailure)
    }

    @Test
    fun `expected fee persistence and 6-section final navigation mapping work accurately`() = runTest {
        SecurityUtils.setExpectedFeePaisa(context, 150000L)
        assertEquals(150000L, SecurityUtils.getExpectedFeePaisa(context))

        assertEquals(
            listOf(
                PrimaryNavSection.DASHBOARD,
                PrimaryNavSection.STUDENTS,
                PrimaryNavSection.PASSES,
                PrimaryNavSection.QR_SCANNER,
                PrimaryNavSection.FINANCE,
                PrimaryNavSection.SETTINGS
            ),
            PrimaryNavSection.entries
        )

        assertEquals(PrimaryNavSection.DASHBOARD to 0, AppModule.DASHBOARD.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.STUDENTS to 1, AppModule.STUDENTS.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.STUDENTS to 3, AppModule.EXCEL_IMPORT.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.STUDENTS to 4, AppModule.REPORTS.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.PASSES to 0, AppModule.PASS_STUDIO.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.PASSES to 1, AppModule.ATTENDANCE.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.PASSES to 2, AppModule.WHATSAPP.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.QR_SCANNER to 0, AppModule.QR_SCANNER.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.FINANCE to 0, AppModule.FINANCIAL.toWorkspaceDestination())
        assertEquals(PrimaryNavSection.SETTINGS to 0, AppModule.SETTINGS.toWorkspaceDestination())
    }
}
