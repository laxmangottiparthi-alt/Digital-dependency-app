package com.example.focus

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.R

class FocusDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}

data class PersistedFocusSession(
    val endMillis: Long,
    val selectedMinutes: Int,
    val lockActive: Boolean
)

/**
 * Manages optional Device Admin auto-lock, screen-lock credential verification,
 * persisted session recovery across locks/process death, and end-of-session wake alarms.
 */
object FocusLockManager {

    private const val PREFS_NAME = "digital_dependency_focus_lock"
    private const val KEY_AUTO_LOCK_ENABLED = "auto_lock_enabled"
    private const val KEY_END_MILLIS = "focus_end_millis"
    private const val KEY_SELECTED_MINUTES = "focus_selected_minutes"
    private const val KEY_LOCK_ACTIVE = "focus_lock_active"
    private const val KEY_COMPLETED_FLAG = "focus_completed_flag"

    const val REQ_FOCUS_COMPLETE = 4101

    fun adminComponent(context: Context): ComponentName {
        return ComponentName(context.applicationContext, FocusDeviceAdminReceiver::class.java)
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return runCatching { dpm.isAdminActive(adminComponent(context)) }.getOrDefault(false)
    }

    fun createEnableDeviceAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }
    }

    /**
     * Fallback intent that opens Android's Device Admin Apps screen directly
     * (useful on OEM skins like realme UI / ColorOS when ACTION_ADD_DEVICE_ADMIN is suppressed).
     */
    fun createDeviceAdminSettingsIntent(): Intent {
        return Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.DeviceAdminSettings"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createSecuritySettingsIntent(): Intent {
        return Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createAppDetailsIntent(context: Context): Intent {
        return Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Locks the device screen immediately using DevicePolicyManager when Device Admin is enabled.
     * Returns true if the OS accepted the lock request.
     */
    fun lockScreenNow(context: Context): Boolean {
        if (!isDeviceAdminActive(context)) return false
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return runCatching {
            dpm.lockNow()
            true
        }.getOrDefault(false)
    }

    fun isDeviceSecure(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return false
        return runCatching { km.isDeviceSecure }.getOrDefault(false)
    }

    /**
     * Builds the system PIN / Pattern / Password / Biometric confirmation screen intent.
     * Returns null when no device screen lock is configured.
     */
    @Suppress("DEPRECATION")
    fun createConfirmCredentialIntent(
        context: Context,
        title: String = "Unlock Focus Session",
        description: String = "Confirm your screen lock to open or pause before your focus timer ends."
    ): Intent? {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return null
        if (!runCatching { km.isDeviceSecure }.getOrDefault(false)) return null
        return runCatching { km.createConfirmDeviceCredentialIntent(title, description) }.getOrNull()
    }

    fun isAutoLockEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_AUTO_LOCK_ENABLED, true)
    }

    fun setAutoLockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_LOCK_ENABLED, enabled).apply()
    }

    fun saveActiveSession(
        context: Context,
        endMillis: Long,
        selectedMinutes: Int,
        lockActive: Boolean
    ) {
        prefs(context).edit()
            .putLong(KEY_END_MILLIS, endMillis)
            .putInt(KEY_SELECTED_MINUTES, selectedMinutes)
            .putBoolean(KEY_LOCK_ACTIVE, lockActive)
            .putBoolean(KEY_COMPLETED_FLAG, false)
            .apply()
    }

    fun loadActiveSession(context: Context): PersistedFocusSession? {
        val p = prefs(context)
        val endMillis = p.getLong(KEY_END_MILLIS, 0L)
        if (endMillis <= 0L) return null
        return PersistedFocusSession(
            endMillis = endMillis,
            selectedMinutes = p.getInt(KEY_SELECTED_MINUTES, 25),
            lockActive = p.getBoolean(KEY_LOCK_ACTIVE, false)
        )
    }

    fun markCompletedAndClear(context: Context) {
        prefs(context).edit()
            .remove(KEY_END_MILLIS)
            .putBoolean(KEY_LOCK_ACTIVE, false)
            .putBoolean(KEY_COMPLETED_FLAG, true)
            .apply()
    }

    fun consumeCompletedFlag(context: Context): Boolean {
        val p = prefs(context)
        val completed = p.getBoolean(KEY_COMPLETED_FLAG, false)
        if (completed) {
            p.edit().putBoolean(KEY_COMPLETED_FLAG, false).apply()
        }
        return completed
    }

    fun clearActiveSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_END_MILLIS)
            .putBoolean(KEY_LOCK_ACTIVE, false)
            .putBoolean(KEY_COMPLETED_FLAG, false)
            .apply()
    }

    fun scheduleFocusCompleteAlarm(context: Context, endMillis: Long, selectedMinutes: Int) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context.applicationContext, FocusCompleteReceiver::class.java).apply {
            putExtra(FocusCompleteReceiver.EXTRA_MINUTES, selectedMinutes)
        }
        val pi = PendingIntent.getBroadcast(
            context.applicationContext,
            REQ_FOCUS_COMPLETE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMillis, pi)
    }

    fun cancelFocusCompleteAlarm(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context.applicationContext, FocusCompleteReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context.applicationContext,
            REQ_FOCUS_COMPLETE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarm.cancel(pi)
            pi.cancel()
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
