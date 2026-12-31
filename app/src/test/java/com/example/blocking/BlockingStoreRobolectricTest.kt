package com.example.blocking

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlockingStoreRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        BlockingStore.saveConfig(context, BlockingConfig())
        BlockingStore.clearLocalBlockingStats(context)
    }

    @Test
    fun `content rules respect schedule and temporary pause`() {
        BlockingStore.toggleRule(context, ContentRuleId.YT_SHORTS, true)
        BlockingStore.toggleRule(context, ContentRuleId.IG_REELS, true)
        val scheduled = BlockingStore.getConfig(context).copy(
            scheduleEnabled = true,
            scheduleStartHour = 9,
            scheduleEndHour = 18
        )
        BlockingStore.saveConfig(context, scheduled)

        assertTrue(scheduled.isRuleActiveNow(ContentRuleId.YT_SHORTS, hourOfDay = 10))
        assertFalse(scheduled.isRuleActiveNow(ContentRuleId.YT_SHORTS, hourOfDay = 21))

        // Focus Mode activates rule even outside schedule
        BlockingStore.setActiveFocusProtection(
            context,
            active = true,
            rules = setOf(ContentRuleId.IG_REELS),
            modeName = "Deep Focus"
        )
        val focused = BlockingStore.getConfig(context)
        assertTrue(focused.isRuleActiveNow(ContentRuleId.IG_REELS, hourOfDay = 22))

        // Temporary pause suspends all rules
        BlockingStore.setTemporaryOverride(context, minutes = 10)
        val paused = BlockingStore.getConfig(context)
        assertFalse(paused.isRuleActiveNow(ContentRuleId.YT_SHORTS, hourOfDay = 10))
        assertFalse(paused.isRuleActiveNow(ContentRuleId.IG_REELS, hourOfDay = 22))
    }

    @Test
    fun `app daily limit and focus block evaluate accurately`() {
        val rule = AppLimitRule(
            packageName = "com.example.distract",
            appName = "Distract",
            dailyLimitMinutes = 30,
            blockCompletely = false,
            blockDuringFocus = true
        )
        BlockingStore.upsertAppLimit(context, rule)
        BlockingStore.updateTodayUsageCache(context, mapOf("com.example.distract" to 35))

        val cfg = BlockingStore.getConfig(context)
        val (overLimit, reason) = cfg.isAppBlockedNow(
            packageName = "com.example.distract",
            todayMinutes = BlockingStore.getTodayUsageMinutesFor(context, "com.example.distract"),
            hourOfDay = 12
        )
        assertTrue(overLimit)
        assertTrue(reason?.contains("30m") == true)

        val (underLimit, _) = cfg.isAppBlockedNow(
            packageName = "com.example.distract",
            todayMinutes = 10,
            hourOfDay = 12
        )
        assertFalse(underLimit)
    }

    @Test
    fun `restriction events and focus session history persist`() {
        val start = System.currentTimeMillis() - 60_000L
        BlockingStore.recordRestrictionEvent(context, "com.google.android.youtube", "YouTube", "Shorts blocked")
        BlockingStore.recordFocusSession(context, "Study Mode", durationMinutes = 25, completed = true, startMillis = start)

        assertEquals(1, BlockingStore.eventsFlow.value.size)
        val session = BlockingStore.focusHistoryFlow.value.firstOrNull()
        assertNotNull(session)
        assertEquals("Study Mode", session?.modeName)
        assertEquals(25, session?.durationMinutes)
        assertEquals(1, session?.distractionsBlocked)
    }

    @Test
    fun `manifest declares DistractionBlockerService with BIND_ACCESSIBILITY_SERVICE`() {
        val services = context.packageManager.queryIntentServices(
            Intent(AccessibilityService.SERVICE_INTERFACE),
            PackageManager.GET_META_DATA
        )
        val match = services.firstOrNull {
            it.serviceInfo.name == DistractionBlockerService::class.java.name
        }
        assertNotNull(match)
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", match?.serviceInfo?.permission)
    }
}
