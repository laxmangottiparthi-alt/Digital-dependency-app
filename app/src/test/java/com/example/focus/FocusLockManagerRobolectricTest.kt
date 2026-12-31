package com.example.focus

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FocusLockManagerRobolectricTest {

    @Test
    fun `auto lock defaults true and persists updates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(FocusLockManager.isAutoLockEnabled(context))

        FocusLockManager.setAutoLockEnabled(context, false)
        assertFalse(FocusLockManager.isAutoLockEnabled(context))

        FocusLockManager.setAutoLockEnabled(context, true)
        assertTrue(FocusLockManager.isAutoLockEnabled(context))
    }

    @Test
    fun `active focus session persists and clears cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val endMillis = System.currentTimeMillis() + 25L * 60_000L

        FocusLockManager.saveActiveSession(
            context = context,
            endMillis = endMillis,
            selectedMinutes = 25,
            lockActive = true
        )

        val loaded = FocusLockManager.loadActiveSession(context)
        assertNotNull(loaded)
        assertEquals(endMillis, loaded?.endMillis)
        assertEquals(25, loaded?.selectedMinutes)
        assertTrue(loaded?.lockActive == true)

        FocusLockManager.clearActiveSession(context)
        assertNull(FocusLockManager.loadActiveSession(context))
    }

    @Test
    fun `lockScreenNow returns false safely without device admin`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(FocusLockManager.isDeviceAdminActive(context))
        assertFalse(FocusLockManager.lockScreenNow(context))
    }

    @Test
    fun `FocusCompleteReceiver lifts lock and sets completion flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FocusLockManager.saveActiveSession(
            context = context,
            endMillis = System.currentTimeMillis() + 60_000L,
            selectedMinutes = 45,
            lockActive = true
        )

        val receiver = FocusCompleteReceiver()
        val intent = Intent(context, FocusCompleteReceiver::class.java).apply {
            putExtra(FocusCompleteReceiver.EXTRA_MINUTES, 45)
        }
        receiver.onReceive(context, intent)

        assertNull(FocusLockManager.loadActiveSession(context))
        assertTrue(FocusLockManager.consumeCompletedFlag(context))
        // Second consume returns false (one-shot flag)
        assertFalse(FocusLockManager.consumeCompletedFlag(context))
    }

    @Test
    fun `manifest exposes FocusDeviceAdminReceiver for ACTION_DEVICE_ADMIN_ENABLED`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val matches = context.packageManager.queryBroadcastReceivers(
            Intent(DeviceAdminReceiver.ACTION_DEVICE_ADMIN_ENABLED),
            PackageManager.GET_META_DATA
        )
        val receiver = matches.firstOrNull {
            it.activityInfo.name == FocusDeviceAdminReceiver::class.java.name
        }
        assertNotNull(receiver)
        assertEquals("android.permission.BIND_DEVICE_ADMIN", receiver?.activityInfo?.permission)
        assertNotNull(receiver?.activityInfo?.metaData?.getInt(DeviceAdminReceiver.DEVICE_ADMIN_META_DATA))
    }
}
