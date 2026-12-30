package com.example.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppUsageRecord
import com.example.data.model.AppUsageSession
import com.example.data.model.DailyRecord
import com.example.data.model.DailyTrackingMeta
import com.example.usage.UsageStatsCollector
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalUsageStoreRobolectricTest {

    @Test
    fun `cloud sync preference defaults true and is isolated per uid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalUsageStore(context)

        assertTrue(store.isCloudSyncEnabled("uid_alpha"))
        assertTrue(store.isCloudSyncEnabled("uid_beta"))

        store.setCloudSyncEnabled("uid_alpha", false)

        assertFalse(store.isCloudSyncEnabled("uid_alpha"))
        assertTrue(store.isCloudSyncEnabled("uid_beta"))
    }

    @Test
    fun `saveCache and loadCache round-trip records sessions and tracking metadata`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalUsageStore(context)
        val uid = "uid_roundtrip"

        val cache = LocalUsageCache(
            dailyRecords = listOf(
                DailyRecord(
                    id = "2026-06-10",
                    dateKey = "2026-06-10",
                    totalMinutes = 95,
                    appCount = 2,
                    educationalMinutes = 35,
                    entertainmentMinutes = 60,
                    wellnessScore = 78,
                    longSessions = 1,
                    rapidReopens = 3,
                    focusWindowMinutes = 25,
                    lateNightMinutes = 10
                )
            ),
            appUsage = listOf(
                AppUsageRecord(
                    id = "2026-06-10_com.example.reader",
                    packageName = "com.example.reader",
                    appName = "Reader",
                    dateKey = "2026-06-10",
                    minutes = 35,
                    launchCount = 2,
                    longestSessionMinutes = 20,
                    category = "EDUCATIONAL",
                    manual = false
                )
            ),
            sessions = listOf(
                AppUsageSession(
                    dateKey = "2026-06-10",
                    packageName = "com.example.reader",
                    appName = "Reader",
                    startMillis = 1_780_000_000_000L,
                    endMillis = 1_780_001_200_000L,
                    durationMinutes = 20,
                    ongoing = true
                )
            ),
            dailyMeta = mapOf(
                "2026-06-10" to DailyTrackingMeta(
                    dateKey = "2026-06-10",
                    firstUsedAtMillis = 1_780_000_000_000L,
                    lastUsedAtMillis = 1_780_005_000_000L,
                    usedFallbackPackages = setOf("com.example.fallback"),
                    totalLaunches = 5,
                    longestSessionMinutes = 45,
                    longestSessionAppName = "Video",
                    launchCountReliable = true
                )
            ),
            lastSyncedAtMillis = 1_780_006_000_000L
        )

        store.saveCache(uid, cache)
        val loaded = store.loadCache(uid)

        assertEquals(1, loaded.dailyRecords.size)
        assertEquals(95L, loaded.dailyRecords.first().totalMinutes)
        assertEquals(1, loaded.appUsage.size)
        assertEquals("Reader", loaded.appUsage.first().appName)
        assertEquals(1, loaded.sessions.size)
        assertTrue(loaded.sessions.first().ongoing)
        assertEquals(1_780_006_000_000L, loaded.lastSyncedAtMillis)

        val meta = loaded.dailyMeta["2026-06-10"]
        assertEquals(1_780_000_000_000L, meta?.firstUsedAtMillis)
        assertEquals(1_780_005_000_000L, meta?.lastUsedAtMillis)
        assertEquals(setOf("com.example.fallback"), meta?.usedFallbackPackages)
        assertEquals("Video", meta?.longestSessionAppName)
        assertTrue(meta?.launchCountReliable == true)
    }

    @Test
    fun `clearUserCache removes only targeted user history`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalUsageStore(context)

        store.saveCache("uid_one", LocalUsageCache(lastSyncedAtMillis = 12345L))
        store.saveCache("uid_two", LocalUsageCache(lastSyncedAtMillis = 67890L))

        store.clearUserCache("uid_one")

        assertEquals(0L, store.loadCache("uid_one").lastSyncedAtMillis)
        assertEquals(67890L, store.loadCache("uid_two").lastSyncedAtMillis)
    }

    @Test
    fun `hasUsageAccess reflects AppOps mode accurately under Robolectric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        val shadow = org.robolectric.Shadows.shadowOf(appOps)

        shadow.setMode(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
            android.app.AppOpsManager.MODE_IGNORED
        )
        assertFalse(UsageStatsCollector.hasUsageAccess(context))

        shadow.setMode(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
            android.app.AppOpsManager.MODE_ALLOWED
        )
        assertTrue(UsageStatsCollector.hasUsageAccess(context))
    }
}
