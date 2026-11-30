package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GatherDeskDatabase
import com.example.data.model.AttendanceStatus
import com.example.data.model.Gender
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import com.example.data.repository.AuthAndConfigRepository
import com.example.data.repository.FinanceAndBackupRepository
import com.example.data.repository.QrVerificationOutcome
import com.example.data.repository.StudentAndOperationsRepository
import com.example.data.repository.StudentDraft
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GatherDeskUiAndPersistenceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app launches into generic dashboard without university strings or auth gate and navigates cleanly`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("minimal_dashboard_list").assertIsDisplayed()
        composeRule.onNodeWithTag("dash_customize_event_btn").assertExists()
        composeRule.onNodeWithTag("dash_design_pass_btn").assertExists()
        composeRule.onNodeWithTag("minimal_dashboard_list")
            .performScrollToNode(hasTestTag("dash_stat_total_registered"))
        composeRule.onNodeWithTag("dash_stat_total_registered").assertExists()
        composeRule.onNodeWithTag("dash_stat_successful_checkins").assertExists()
        composeRule.onNodeWithTag("dash_stat_pending_checkins").assertExists()

        val forbiddenLegacyStrings = listOf(
            "Enter Passcode",
            "Sign In",
            "Sign Out",
            "Aliyan",
            "Riphah",
            "Faisalabad",
            "Your Event Name",
            "GT2026",
            "Samad",
            "Assalam-o-Alaikum"
        )
        forbiddenLegacyStrings.forEach { forbidden ->
            assertEquals(
                "Unexpected legacy string '$forbidden' rendered in generic GatherDesk UI",
                0,
                composeRule.onAllNodesWithText(forbidden, substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().size
            )
        }

        val navTags = listOf(
            "nav_dashboard",
            "nav_students",
            "nav_passes",
            "nav_qr_scanner",
            "nav_finance",
            "nav_settings"
        )
        navTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).assertExists().performClick()
            composeRule.waitForIdle()
        }

        // Open Pass Studio via bottom nav and test live template, orientation & QR controls
        composeRule.onNodeWithTag("nav_passes").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pass_landscape_preview_card").assertExists()
        composeRule.onNodeWithTag("pass_flip_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pass_flip_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pass_studio_list")
            .performScrollToNode(hasTestTag("pass_ori_vertical"))
        composeRule.onNodeWithTag("pass_ori_vertical").performClick()
        composeRule.waitForIdle()

        // Navigate back to Dashboard and open Event Setup
        composeRule.onNodeWithTag("nav_dashboard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("minimal_dashboard_list")
            .performScrollToNode(hasTestTag("dash_customize_event_btn"))
        composeRule.onNodeWithTag("dash_customize_event_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("setup_event_title").assertExists()
        composeRule.onNodeWithTag("event_setup_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("minimal_dashboard_list").assertIsDisplayed()
    }

    @Test
    fun `file-backed local room storage persists attendees passes checkins expenses and config across restart`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "standalone_persist_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        fun openDb(): GatherDeskDatabase = Room.databaseBuilder(context, GatherDeskDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
                GatherDeskDatabase.MIGRATION_1_2,
                GatherDeskDatabase.MIGRATION_2_3,
                GatherDeskDatabase.MIGRATION_3_4,
                GatherDeskDatabase.MIGRATION_4_5,
                GatherDeskDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()

        var savedAttendeeId = ""
        var savedPassCode = ""
        var savedQrToken = ""

        val dbSession1 = openDb()
        try {
            val authRepo1 = AuthAndConfigRepository(context, dbSession1)
            val opsRepo1 = StudentAndOperationsRepository(context, dbSession1, authRepo1)
            val finRepo1 = FinanceAndBackupRepository(context, dbSession1, authRepo1)

            authRepo1.ensureSeeded()
            val cfg = dbSession1.eventConfigDao().getConfig()!!
            authRepo1.updateEventConfig(
                cfg.copy(
                    eventTitle = "Global Dev Summit",
                    venue = "Convention Hall A",
                    currencyCode = "USD",
                    isFreeEvent = false,
                    registrationFeeMinor = 5000L,
                    isDateTba = false,
                    eventDate = "2026-09-20",
                    startTime = "09:00 AM",
                    endTime = "05:00 PM",
                    eventTimezone = "America/New_York"
                )
            ).getOrThrow()

            val attendee = opsRepo1.saveStudent(
                StudentDraft(
                    fullName = "Elena Vance",
                    email = "elena@example.org",
                    whatsappNumber = "+1 415 555 0199",
                    organization = "Acme Labs",
                    department = "Engineering",
                    section = "Speaker",
                    semester = Semester.SEM_5,
                    gender = Gender.UNSPECIFIED,
                    paymentMode = PaymentMode.ONLINE,
                    totalAmountPaisa = 5000L,
                    cashAmountPaisa = 0L,
                    onlineAmountPaisa = 5000L,
                    paymentDate = "2026-08-01",
                    transactionRef = "STRIPE-01"
                )
            ).getOrThrow()
            savedAttendeeId = attendee.id

            val pass = opsRepo1.generatePassForStudent(attendee.id).getOrThrow()
            savedPassCode = pass.passCode
            savedQrToken = pass.qrToken

            val scanResult = opsRepo1.verifyAndCheckInQr(pass.qrToken)
            assertTrue(scanResult is QrVerificationOutcome.ValidCheckIn)

            finRepo1.saveExpense(null, "AV Production", "Stage & Audio", 45000L, "2026-08-02", "Main hall").getOrThrow()
        } finally {
            dbSession1.close()
        }

        val dbSession2 = openDb()
        try {
            val authRepo2 = AuthAndConfigRepository(context, dbSession2)
            val opsRepo2 = StudentAndOperationsRepository(context, dbSession2, authRepo2)

            val persistedCfg = dbSession2.eventConfigDao().getConfig()
            assertNotNull(persistedCfg)
            assertEquals("Convention Hall A", persistedCfg!!.venue)
            assertEquals("USD", persistedCfg.currencyCode)
            assertEquals("America/New_York", persistedCfg.eventTimezone)

            val persistedAttendee = dbSession2.studentDao().getById(savedAttendeeId)
            assertNotNull(persistedAttendee)
            assertEquals("Elena Vance", persistedAttendee!!.fullName)
            assertEquals("Acme Labs", persistedAttendee.organization)
            assertEquals(5000L, persistedAttendee.amountPaidPaisa)
            assertEquals(AttendanceStatus.PRESENT.name, persistedAttendee.attendanceStatus)

            val persistedPass = dbSession2.passDao().getByQrToken(savedQrToken)
            assertNotNull(persistedPass)
            assertEquals(savedAttendeeId, persistedPass!!.studentId)
            assertEquals(savedPassCode, persistedPass.passCode)

            val rescanAfterRestart = opsRepo2.verifyAndCheckInQr(savedQrToken)
            assertTrue(rescanAfterRestart is QrVerificationOutcome.AlreadyCheckedIn)

            val persistedExpenses = dbSession2.expenseDao().getAll()
            assertEquals(1, persistedExpenses.size)
            assertEquals(45000L, persistedExpenses.first().amountPaisa)
        } finally {
            dbSession2.close()
            dbFile.delete()
        }
    }
}
