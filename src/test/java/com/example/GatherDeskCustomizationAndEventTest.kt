package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EventConfigEntity
import com.example.data.local.GatherDeskDatabase
import com.example.data.local.PassEntity
import com.example.data.local.StudentEntity
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.EventCategory
import com.example.data.model.FieldRequirement
import com.example.data.model.PassStatus
import com.example.data.model.PassVariant
import com.example.data.repository.AuthAndConfigRepository
import com.example.data.repository.FinanceAndBackupRepository
import com.example.data.repository.QrVerificationOutcome
import com.example.data.repository.StudentAndOperationsRepository
import com.example.data.repository.StudentDraft
import com.example.pass.CustomGuidelineItem
import com.example.pass.GuidelineNumberingStyle
import com.example.pass.PassColorTheme
import com.example.pass.PassCustomColors
import com.example.pass.PassDesignSpec
import com.example.pass.PassEditorHistory
import com.example.pass.PassElementType
import com.example.pass.PassFontFamily
import com.example.pass.PassFontWeight
import com.example.pass.PassGuidelinesSpec
import com.example.pass.PassOrientation
import com.example.pass.PassSizePreset
import com.example.pass.PassTemplateFactory
import com.example.pass.PassTemplateId
import com.example.pass.PassTextAlign
import com.example.pass.QrContentMode
import com.example.service.CurrencyUtils
import com.example.service.DateFormatPreference
import com.example.service.DateTimeUtils
import com.example.service.GatherDeskBrandAssets
import com.example.service.PassPageSide
import com.example.service.PassPdfAndImageExporter
import com.example.service.PassTemplateRenderer
import com.example.service.PhoneNormalizer
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GatherDeskCustomizationAndEventTest {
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
    fun `fresh seed contains zero university or personal terms and neutral international defaults`() = runTest {
        authRepo.ensureSeeded()
        val cfg = db.eventConfigDao().getConfig()!!
        val events = db.eventDao().getAll()
        val guidelines = PassGuidelinesSpec()
        val combinedText = listOf(
            cfg.eventTitle,
            cfg.eventDescription,
            cfg.organizerAttribution,
            cfg.eventIdKey,
            cfg.venue,
            cfg.waOrganizerName,
            cfg.waInviteTemplate,
            cfg.waReminderTemplate,
            cfg.waPassTemplate,
            events.first().title,
            events.first().eventIdKey,
            guidelines.items.joinToString("\n") { it.text }
        ).joinToString("\n")

        val forbidden = listOf(
            "riphah", "riuf", "faisalabad", "get together 2026", "gt2026",
            "gd26", "samad", "aliyan", "ahmad", "assalam", "pkr 3,000"
        )
        forbidden.forEach { term ->
            assertFalse(
                "Seeded state must not contain '$term'",
                combinedText.contains(term, ignoreCase = true)
            )
        }
        assertTrue(db.studentDao().getAll().isEmpty())
    }

    @Test
    fun `multi-event creation switching and deletion strictly isolate event data`() = runTest {
        authRepo.ensureSeeded()
        val defaultEvent = db.eventDao().getAll().first()

        // Create Event A (Paid USD, New York)
        val eventA = authRepo.createEvent(
            title = "Global Tech Summit",
            category = EventCategory.SUMMIT,
            currencyCode = "USD",
            isFreeEvent = false,
            registrationFeeMinor = 4999L,
            eventTimezone = "America/New_York"
        ).getOrThrow()

        val attendeeA = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Alice Mercer",
                email = "alice@summit.org",
                whatsappNumber = "+1 212 555 0101",
                organization = "Summit Labs",
                totalAmountPaisa = 4999L,
                cashAmountPaisa = 4999L
            )
        ).getOrThrow()
        val passA = opsRepo.generatePassForStudent(attendeeA.id).getOrThrow()
        financeRepo.saveExpense(null, "Keynote Stage", "Venue", 12000L, "2026-07-01", "Event A expense").getOrThrow()

        // Create Event B (Free JPY, Tokyo)
        val eventB = authRepo.createEvent(
            title = "Tokyo Design Meetup",
            category = EventCategory.MEETUP,
            currencyCode = "JPY",
            isFreeEvent = true,
            registrationFeeMinor = 0L,
            eventTimezone = "Asia/Tokyo"
        ).getOrThrow()

        val attendeeB = opsRepo.saveStudent(
            StudentDraft(
                fullName = "Kenji Sato",
                email = "kenji@design.jp",
                whatsappNumber = "+81 90 1234 5678",
                organization = "Studio Tokyo",
                totalAmountPaisa = 0L
            )
        ).getOrThrow()

        // Active config is now Event B
        val cfgB = db.eventConfigDao().getConfig()!!
        assertEquals(eventB.id, cfgB.eventUuid)
        assertEquals("JPY", cfgB.currencyCode)
        assertEquals("Asia/Tokyo", cfgB.eventTimezone)
        assertTrue(cfgB.isFreeEvent)

        // Verify strict per-event scoping
        assertEquals(listOf(attendeeA.id), db.studentDao().getAll().filter { it.eventId == eventA.id }.map { it.id })
        assertEquals(listOf(attendeeB.id), db.studentDao().getAll().filter { it.eventId == eventB.id }.map { it.id })
        assertEquals(1, db.passDao().getAll().count { it.eventId == eventA.id })
        assertEquals(0, db.passDao().getAll().count { it.eventId == eventB.id })
        assertEquals(1, db.expenseDao().getAll().count { it.eventId == eventA.id })
        assertEquals(0, db.expenseDao().getAll().count { it.eventId == eventB.id })

        // Switch back to Event A and verify config restores USD + fee + New York
        val switchedA = authRepo.switchActiveEvent(eventA.id).getOrThrow()
        assertEquals("Global Tech Summit", switchedA.eventTitle)
        assertEquals("USD", switchedA.currencyCode)
        assertEquals(4999L, switchedA.registrationFeeMinor)
        assertEquals("America/New_York", switchedA.eventTimezone)

        // Pass A still verifies under Event A
        assertTrue(opsRepo.verifyAndCheckInQr(passA.qrToken) is QrVerificationOutcome.ValidCheckIn)

        // Delete active Event A -> switches cleanly to remaining event
        authRepo.deleteEvent(eventA.id).getOrThrow()
        val remaining = db.eventDao().getAll().map { it.id }
        assertFalse(eventA.id in remaining)
        assertTrue(defaultEvent.id in remaining && eventB.id in remaining)
    }

    @Test
    fun `international currencies dates timezones and optional attendee field policies work end to end`() = runTest {
        authRepo.ensureSeeded()

        // Currency formatting & parsing across decimal digits
        assertEquals(4999L, CurrencyUtils.parseAmountToMinorUnits("$49.99", "USD"))
        assertEquals("$49.99", CurrencyUtils.formatMinorUnits(4999L, "USD"))
        assertEquals("€120", CurrencyUtils.formatMinorUnits(12000L, "EUR"))
        assertEquals("PKR 3,000", CurrencyUtils.formatMinorUnits(300000L, "PKR"))
        assertEquals(5000L, CurrencyUtils.parseAmountToMinorUnits("¥5,000", "JPY"))
        assertEquals("¥5,000", CurrencyUtils.formatMinorUnits(5000L, "JPY"))

        // Date format styles & timezones
        assertEquals("2026-09-15", DateTimeUtils.formatDatePretty("2026-09-15", "UTC", DateFormatPreference.ISO_YYYY_MM_DD))
        assertEquals("09/15/2026", DateTimeUtils.formatDatePretty("2026-09-15", "UTC", DateFormatPreference.US_MM_DD_YYYY))
        assertEquals("15/09/2026", DateTimeUtils.formatDatePretty("2026-09-15", "UTC", DateFormatPreference.EU_DD_MM_YYYY))

        // Configure policy: require email & organization, make phone optional
        val policy = AttendeeFieldPolicy(
            email = FieldRequirement.REQUIRED,
            phone = FieldRequirement.OPTIONAL,
            organization = FieldRequirement.REQUIRED,
            payment = FieldRequirement.OPTIONAL
        )
        authRepo.saveAttendeeFieldPolicy(policy).getOrThrow()

        val missingEmail = opsRepo.saveStudent(
            StudentDraft(fullName = "No Email Guest", organization = "Acme", whatsappNumber = "")
        )
        assertTrue(missingEmail.isFailure)

        val validWithoutPhone = opsRepo.saveStudent(
            StudentDraft(fullName = "Name Only Guest", email = "guest@acme.io", organization = "Acme", whatsappNumber = "")
        ).getOrThrow()
        assertEquals("", validWithoutPhone.normalizedWhatsapp)
        assertEquals("guest@acme.io", validWithoutPhone.email)
    }

    @Test
    fun `all 7 pass templates horizontal and vertical and all 9 color themes plus custom colors render cleanly`() {
        val sampleStudent = StudentEntity(
            id = "att_1",
            fullName = "Dr. Jordan Hayes",
            photoUri = null,
            whatsappNumber = "+1 415 555 0100",
            normalizedWhatsapp = "+14155550100",
            department = "Keynote Speaker",
            section = "Main Stage",
            semester = "SEM_5",
            gender = "UNSPECIFIED",
            amountPaidPaisa = 7500L,
            cashAmountPaisa = 0L,
            onlineAmountPaisa = 7500L,
            paymentMode = "ONLINE",
            paymentDate = "2026-08-01",
            transactionRef = "REF-1",
            passStatus = PassStatus.ACTIVE.name,
            attendanceStatus = "PENDING",
            checkInMethod = "NONE",
            checkInTimestamp = null,
            createdBy = "Organizer",
            updatedBy = "Organizer",
            createdAt = 1000L,
            updatedAt = 1000L,
            email = "jordan@example.com",
            organization = "Horizon AI",
            registrationNumber = "SPK-04",
            roleOrGroup = "Keynote Speaker"
        )
        val samplePass = PassEntity(
            id = "pass_1",
            passCode = "EV01-0001-ABCD",
            qrToken = "GD.TEST.TOKEN.001",
            studentId = sampleStudent.id,
            variant = PassVariant.VIP.name,
            status = PassStatus.ACTIVE.name,
            issuedBy = "Organizer",
            issuedAt = 1000L,
            revokedBy = null,
            revokedAt = null,
            revokeReason = null,
            eventSnapshotHash = "HASH1",
            eventIdKey = "EVENT-001"
        )
        val sampleCfg = EventConfigEntity(
            id = 1,
            eventTitle = "World Product Conference",
            eventDescription = "Annual Summit & Expo",
            eventDate = "2026-10-12",
            isDateTba = false,
            startTime = "09:00 AM",
            endTime = "05:30 PM",
            venue = "Grand Palais",
            venueCity = "Paris",
            venueCountry = "France",
            organizingOrg = "GatherConf",
            organizingTeam = "Program Committee",
            organizerAttribution = "",
            expectedMinAttendance = null,
            expectedMaxAttendance = null,
            antiPassbackMinutes = 15,
            zeroKnowledgePrivacy = false,
            updatedBy = "Organizer",
            updatedAt = 1000L,
            currencyCode = "EUR",
            isFreeEvent = false,
            registrationFeeMinor = 7500L
        )

        // All 7 templates x Horizontal & Vertical
        PassTemplateId.entries.forEach { tpl ->
            PassOrientation.entries.forEach { ori ->
                val spec = PassTemplateFactory.createDefaultSpec(tpl, ori, PassColorTheme.IVORY_GOLD)
                val (logicalW, logicalH) = spec.sizePreset.logicalSize(ori)
                val audit = PassTemplateRenderer.auditPassLayout(context, sampleStudent, samplePass, sampleCfg, spec)
                assertFalse(
                    "Unexpected text overlap in $tpl / $ori",
                    audit.hasOverlappingTextBlocks()
                )
                val bmp = PassTemplateRenderer.renderPassFrontBitmap(context, sampleStudent, samplePass, sampleCfg, spec)
                assertEquals((logicalW * PassTemplateRenderer.PRINT_SCALE).toInt(), bmp.width)
                assertEquals((logicalH * PassTemplateRenderer.PRINT_SCALE).toInt(), bmp.height)
                bmp.recycle()
            }
        }

        // All 9 color themes + custom hex palette override
        val cornerPixels = PassColorTheme.entries.map { theme ->
            val spec = PassTemplateFactory.createDefaultSpec(
                PassTemplateId.CLASSIC_HORIZONTAL,
                PassOrientation.HORIZONTAL,
                theme
            )
            val bmp = PassTemplateRenderer.renderPassFrontBitmap(context, sampleStudent, samplePass, sampleCfg, spec)
            val px = bmp.getPixel(4, 4)
            assertEquals(Color.parseColor(theme.palette.backgroundHex), px)
            bmp.recycle()
            px
        }
        assertEquals(9, cornerPixels.toSet().size)

        val customSpec = PassDesignSpec(
            theme = PassColorTheme.IVORY_GOLD,
            customColors = PassCustomColors(backgroundHex = "#123456")
        )
        val customBmp = PassTemplateRenderer.renderPassFrontBitmap(context, sampleStudent, samplePass, sampleCfg, customSpec)
        assertEquals(Color.parseColor("#123456"), customBmp.getPixel(4, 4))
        customBmp.recycle()
    }

    @Test
    fun `interactive pass editor transforms bounds clamping undo redo reset qr modes and custom logo`() = runTest {
        authRepo.ensureSeeded()

        // Bounds clamping + Undo/Redo + Reset
        val baseSpec = PassTemplateFactory.createDefaultSpec(PassTemplateId.CLASSIC_HORIZONTAL)
        var history = PassEditorHistory(baseSpec)

        val movedSpec = baseSpec.updateElement(PassElementType.ATTENDEE_NAME) {
            it.copy(
                xRatio = -0.5f,
                yRatio = 2.0f,
                widthRatio = 0.50f,
                heightRatio = 0.14f,
                fontFamily = PassFontFamily.TECH_MONO,
                fontWeight = PassFontWeight.BOLD,
                alignment = PassTextAlign.CENTER,
                fontSizeSp = 32f
            )
        }
        val clampedName = movedSpec.element(PassElementType.ATTENDEE_NAME)!!
        assertTrue(clampedName.xRatio >= 0.03f)
        assertTrue(clampedName.yRatio + clampedName.heightRatio <= 0.971f)
        assertEquals(PassFontFamily.TECH_MONO, clampedName.fontFamily)

        history = history.push(movedSpec)
        assertTrue(history.canUndo)
        history = history.undo()
        assertEquals(baseSpec, history.current)
        assertTrue(history.canRedo)
        history = history.redo()
        assertEquals(movedSpec, history.current)

        val hiddenSpec = movedSpec.updateElement(PassElementType.REGISTRATION_FEE) { it.copy(visible = false) }
        val cfg = db.eventConfigDao().getConfig()!!.copy(eventTitle = "Studio Test Event")
        val attendee = opsRepo.saveStudent(
            StudentDraft(fullName = "Noah Brooks", email = "noah@example.com")
        ).getOrThrow()
        val pass = opsRepo.generatePassForStudent(attendee.id).getOrThrow()

        val hiddenAudit = PassTemplateRenderer.auditPassLayout(context, attendee, pass, cfg, hiddenSpec)
        assertTrue(hiddenAudit.frontBlocks.none { it.label == PassElementType.REGISTRATION_FEE.name })

        // QR disabled renders cleanly without QR box
        val qrOffSpec = baseSpec.copy(qrEnabled = false)
        val qrOffAudit = PassTemplateRenderer.auditPassLayout(context, attendee, pass, cfg, qrOffSpec)
        assertNull(qrOffAudit.qrBox)

        // All 3 QR Content Modes encode accurately and verify at check-in
        val passIdSpec = baseSpec.copy(qrEnabled = true, qrContentMode = QrContentMode.PASS_ID)
        val urlSpec = baseSpec.copy(
            qrEnabled = true,
            qrContentMode = QrContentMode.CUSTOM_URL,
            qrCustomBaseUrl = "https://events.example.org/checkin"
        )
        fun decodeQr(spec: PassDesignSpec): String {
            val bmp = PassTemplateRenderer.renderPassFrontBitmap(context, attendee, pass, cfg, spec)
            val qrBox = PassTemplateRenderer.auditPassLayout(context, attendee, pass, cfg, spec).qrBox!!
            val scale = PassTemplateRenderer.PRINT_SCALE
            val crop = Bitmap.createBitmap(
                bmp,
                (qrBox.left * scale).toInt(),
                (qrBox.top * scale).toInt(),
                (qrBox.width() * scale).toInt(),
                (qrBox.height() * scale).toInt()
            )
            val pixels = IntArray(crop.width * crop.height)
            crop.getPixels(pixels, 0, crop.width, 0, 0, crop.width, crop.height)
            return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(crop.width, crop.height, pixels)))).text
        }
        val decodedPassId = decodeQr(passIdSpec)
        val decodedUrl = decodeQr(urlSpec)
        assertEquals(pass.passCode, decodedPassId)
        assertTrue(decodedUrl.contains(pass.passCode))
        assertTrue(opsRepo.verifyAndCheckInQr(decodedUrl) is QrVerificationOutcome.ValidCheckIn)

        // Upload non-square transparent PNG logo & verify alpha + non-circular preservation
        val logoBmp = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        logoBmp.eraseColor(Color.TRANSPARENT)
        for (y in 15..45) {
            for (x in 20..100) {
                logoBmp.setPixel(x, y, Color.parseColor("#D4AF37"))
            }
        }
        val pngBytes = ByteArrayOutputStream().use { baos ->
            logoBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            baos.toByteArray()
        }
        logoBmp.recycle()

        val updatedCfgWithLogo = authRepo.saveCustomLogoBytes(pngBytes, "png").getOrThrow()
        assertTrue(updatedCfgWithLogo.customLogoPath.isNotBlank())
        val loadedLogo = GatherDeskBrandAssets.loadCustomLogoBitmap(updatedCfgWithLogo.customLogoPath)
        assertNotNull(loadedLogo)
        assertEquals(120, loadedLogo!!.width)
        assertEquals(60, loadedLogo.height)
        assertEquals(Color.TRANSPARENT, loadedLogo.getPixel(0, 0))

        val frontWithLogo = PassTemplateRenderer.renderPassFrontBitmap(context, attendee, pass, updatedCfgWithLogo, baseSpec)
        val auditWithLogo = PassTemplateRenderer.auditPassLayout(context, attendee, pass, updatedCfgWithLogo, baseSpec)
        val logoBlock = auditWithLogo.frontBlocks.firstOrNull { it.label == PassElementType.LOGO.name }
        assertNotNull(logoBlock)
        // Corner of logo box stays Ivory background (transparent corner preserved)
        assertEquals(
            Color.parseColor("#F8F6F1"),
            frontWithLogo.getPixel(
                (logoBlock!!.rect.left * PassTemplateRenderer.PRINT_SCALE).toInt() + 1,
                (logoBlock.rect.top * PassTemplateRenderer.PRINT_SCALE).toInt() + 1
            )
        )
        // Center of logo box rendered the gold pixels
        assertNotEquals(
            Color.parseColor("#F8F6F1"),
            frontWithLogo.getPixel(
                (logoBlock.rect.centerX() * PassTemplateRenderer.PRINT_SCALE).toInt(),
                (logoBlock.rect.centerY() * PassTemplateRenderer.PRINT_SCALE).toInt()
            )
        )
    }

    @Test
    fun `custom guidelines crud front back rendering and separate guidelines sheet rendering`() = runTest {
        authRepo.ensureSeeded()
        val guidelines = PassGuidelinesSpec(
            items = listOf(
                CustomGuidelineItem(id = "r1", text = "Bring valid photo ID.", showOnPass = true),
                CustomGuidelineItem(id = "r2", text = "Doors open 30 minutes prior.", showOnPass = true),
                CustomGuidelineItem(id = "r3", text = "Internal staff only note.", showOnPass = false)
            ),
            showOnFront = true,
            showOnBack = true,
            separatePdfPage = true,
            numberingStyle = GuidelineNumberingStyle.ZERO_PADDED,
            closingNote = "Welcome to the annual conference!"
        )
        val savedCfg = authRepo.saveGuidelines(guidelines).getOrThrow()
        val attendee = opsRepo.saveStudent(StudentDraft(fullName = "Dana Lin", email = "dana@example.com")).getOrThrow()
        val pass = opsRepo.generatePassForStudent(attendee.id).getOrThrow()

        val audit = PassTemplateRenderer.auditPassLayout(context, attendee, pass, savedCfg)
        assertTrue(audit.frontBlocks.any { it.label == PassElementType.GUIDELINES_BLOCK.name && it.renderedText.contains("01. Bring valid photo ID.") })
        assertTrue(audit.backBlocks.any { it.renderedText.contains("02. Doors open 30 minutes prior.") })
        assertTrue(audit.backBlocks.none { it.renderedText.contains("Internal staff only note.") })
        assertTrue(audit.backBlocks.any { it.label == "back_closing" && it.renderedText == "Welcome to the annual conference!" })

        val plan = PassPdfAndImageExporter.buildDuplexPdfPagePlan(listOf(attendee to pass), savedCfg)
        assertEquals(3, plan.size)
        assertEquals(
            listOf(PassPageSide.PASS, PassPageSide.GUIDELINES, PassPageSide.SEPARATE_GUIDELINES_SHEET),
            plan.map { it.side }
        )
        val separateSheetSpec = plan.last()
        assertEquals(595, separateSheetSpec.widthPx)
        assertEquals(842, separateSheetSpec.heightPx)

        // Verify all 3 pages render cleanly in NATIVE graphics mode (PdfDocument nativeCreateDocument is host-stubbed in Robolectric)
        val frontPng = PassPdfAndImageExporter.exportPassPng(context, attendee, pass, savedCfg, isBack = false)
        val backPng = PassPdfAndImageExporter.exportPassPng(context, attendee, pass, savedCfg, isBack = true)
        assertTrue(frontPng.exists() && frontPng.length() > 1024L)
        assertTrue(backPng.exists() && backPng.length() > 1024L)
        frontPng.delete()
        backPng.delete()

        val a4Bitmap = Bitmap.createBitmap(separateSheetSpec.widthPx, separateSheetSpec.heightPx, Bitmap.Config.ARGB_8888)
        val a4Canvas = android.graphics.Canvas(a4Bitmap)
        val resolvedSpec = PassTemplateRenderer.resolveSpec(savedCfg)
        PassTemplateRenderer.drawSeparateGuidelinesPageToCanvas(
            canvas = a4Canvas,
            context = context,
            config = savedCfg,
            guidelines = guidelines,
            spec = resolvedSpec
        )
        // Top header bar uses primary theme color (non-white), lower body uses white paper
        assertNotEquals(Color.WHITE, a4Bitmap.getPixel(40, 20))
        assertEquals(Color.WHITE, a4Bitmap.getPixel(10, 400))
        a4Bitmap.recycle()
    }
}
