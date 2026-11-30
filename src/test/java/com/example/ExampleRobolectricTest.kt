package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DefaultEventConstants
import com.example.data.local.GatherDeskDatabase
import com.example.pass.PassDesignSpec
import com.example.service.GatherDeskBrandAssets
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("GatherDesk", appName)
    }

    @Test
    fun `database seeds neutral standalone event config without organizer accounts or preloaded attendees`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GatherDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            GatherDeskDatabase.seedInitialStructure(db)
            assertTrue(db.organizerDao().getAll().isEmpty())
            assertTrue(db.studentDao().getAll().isEmpty())
            assertTrue(db.passDao().getAll().isEmpty())
            assertTrue(db.expenseDao().getAll().isEmpty())

            val config = db.eventConfigDao().getConfig()
            assertNotNull(config)
            assertEquals("Your Event Name", config!!.eventTitle)
            assertEquals("", config.organizerAttribution)
            assertTrue(config.isDateTba)
            assertEquals("", config.eventDate)
            assertEquals("", config.venue)
            assertEquals("USD", config.currencyCode)
            assertTrue(config.isFreeEvent)
            assertEquals("+1", config.waCountryCode)
            assertNull(config.expectedMinAttendance)
            assertNull(config.expectedMaxAttendance)

            val events = db.eventDao().getAll()
            assertEquals(1, events.size)
            assertEquals(DefaultEventConstants.DEFAULT_EVENT_KEY, events.first().eventIdKey)
            assertNotNull(db.syncMetadataDao().get())

            // GatherDesk pass branding watermark defaults to OFF
            assertFalse(PassDesignSpec().includeGatherDeskBranding)
        } finally {
            db.close()
        }
    }

    @Test
    fun `official gatherdesk logo and launcher icon resources load with intact proportions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logo = GatherDeskBrandAssets.getLogoBitmap(context)
        assertNotNull(logo)
        assertEquals(logo!!.width, logo.height)
        assertTrue(logo.width >= 192)
        assertTrue(logo.hasAlpha())
        assertEquals(android.graphics.Color.TRANSPARENT, logo.getPixel(0, 0))
        assertTrue(GatherDeskBrandAssets.getFullLogoBitmap(context) === logo)
        assertTrue(GatherDeskBrandAssets.getEmblemBitmap(context) === logo)

        val launcherDrawable = context.getDrawable(R.mipmap.ic_launcher)
        val roundLauncherDrawable = context.getDrawable(R.mipmap.ic_launcher_round)
        val fgDrawable = context.getDrawable(R.drawable.ic_launcher_foreground)
        val bgDrawable = context.getDrawable(R.drawable.ic_launcher_background)
        assertNotNull(launcherDrawable)
        assertNotNull(roundLauncherDrawable)
        assertNotNull(fgDrawable)
        assertNotNull(bgDrawable)

        val decodedDirect = BitmapFactory.decodeResource(context.resources, R.drawable.gatherdesk_logo)
        assertNotNull(decodedDirect)
        assertEquals(196, decodedDirect.width)
        assertEquals(196, decodedDirect.height)
    }
}
