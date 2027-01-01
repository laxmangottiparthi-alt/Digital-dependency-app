package com.example.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.notifications.ReminderScheduler
import java.util.Calendar
import kotlin.math.abs

object SmartNotificationManager {
    private const val CHANNEL_USAGE_PREFIX = "dd_usage_alerts_"
    private const val CHANNEL_ROUTINE_PREFIX = "dd_routine_reminders_"

    fun resolveSoundUri(soundOption: AlertSoundOption, customUriString: String?): Uri? {
        return when (soundOption) {
            AlertSoundOption.SILENT -> null
            AlertSoundOption.CUSTOM -> {
                val parsed = customUriString?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
                parsed ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            AlertSoundOption.GENTLE_ALARM ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            AlertSoundOption.RINGTONE_SHORT ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            AlertSoundOption.DEFAULT_NOTIFICATION ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
    }

    /**
     * Respects device ringer mode (silent/vibrate) and Do Not Disturb interruption filter.
     */
    fun isDeviceQuietOrDnd(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val filter = nm.currentInterruptionFilter
            if (filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
            ) {
                return true
            }
        }
        val audio = context.getSystemService(AudioManager::class.java)
        return audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    fun playPreviewSound(
        context: Context,
        soundOption: AlertSoundOption,
        customUriString: String?
    ): Boolean {
        if (soundOption == AlertSoundOption.SILENT || isDeviceQuietOrDnd(context)) return false
        val uri = resolveSoundUri(soundOption, customUriString) ?: return false
        return runCatching {
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            ringtone.play()
            true
        }.getOrDefault(false)
    }

    fun ensureChannel(
        context: Context,
        isRoutine: Boolean,
        config: SmartAlertsConfig,
        soundOptionOverride: AlertSoundOption? = null,
        customUriOverride: String? = null
    ): String {
        val soundOption = when {
            !config.soundEnabled -> AlertSoundOption.SILENT
            soundOptionOverride != null -> soundOptionOverride
            isRoutine -> config.routineAlertSound
            else -> config.usageAlertSound
        }
        val customUri = customUriOverride ?: if (isRoutine) config.routineCustomSoundUri else config.usageCustomSoundUri
        val soundKey = if (soundOption == AlertSoundOption.CUSTOM) {
            "custom_${abs(customUri.orEmpty().hashCode())}"
        } else {
            soundOption.name.lowercase()
        }
        val channelId = (if (isRoutine) CHANNEL_ROUTINE_PREFIX else CHANNEL_USAGE_PREFIX) +
            "${soundKey}_v${if (config.vibrationEnabled) 1 else 0}_p${config.priority.name.lowercase()}"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return channelId
            if (nm.getNotificationChannel(channelId) == null) {
                val importance = when (config.priority) {
                    NotificationPriorityLevel.LOW -> NotificationManager.IMPORTANCE_LOW
                    NotificationPriorityLevel.DEFAULT -> NotificationManager.IMPORTANCE_DEFAULT
                    NotificationPriorityLevel.HIGH -> NotificationManager.IMPORTANCE_HIGH
                }
                val channel = NotificationChannel(
                    channelId,
                    if (isRoutine) "Daily Routine (${soundOption.label})" else "Smart Usage Alerts (${soundOption.label})",
                    importance
                ).apply {
                    description = if (isRoutine) {
                        "Scheduled reminders for meals, study, breaks, walking, and sleep."
                    } else {
                        "Alerts for app usage limits, daily screen-time targets, and continuous-use breaks."
                    }
                    enableVibration(config.vibrationEnabled)
                    if (soundOption == AlertSoundOption.SILENT || !config.soundEnabled) {
                        setSound(null, null)
                    } else {
                        val soundUri = resolveSoundUri(soundOption, customUri)
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        setSound(soundUri, attrs)
                    }
                }
                nm.createNotificationChannel(channel)
            }
        }
        return channelId
    }

    fun deliverAlert(
        context: Context,
        category: AlertCategory,
        title: String,
        body: String,
        packageName: String? = null,
        routineId: String? = null,
        soundOptionOverride: AlertSoundOption? = null,
        customUriOverride: String? = null,
        bypassQuietHours: Boolean = false
    ): Boolean {
        val config = SmartAlertsStore.getConfig(context)
        if (!bypassQuietHours) {
            if (!config.masterEnabled) return false
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (config.isInQuietHours(hour)) return false
        }

        // Record in local notification history even if OS notification permission is denied.
        SmartAlertsStore.recordHistory(
            context = context,
            category = category,
            title = title,
            body = body,
            packageName = packageName
        )

        if (!ReminderScheduler.hasNotificationPermission(context)) return false

        val isRoutineOrBreak = category == AlertCategory.ROUTINE || category == AlertCategory.BREAK
        val channelId = ensureChannel(
            context = context,
            isRoutine = isRoutineOrBreak,
            config = config,
            soundOptionOverride = soundOptionOverride,
            customUriOverride = customUriOverride
        )

        val notifId = when {
            routineId != null -> 40_000 + abs(routineId.hashCode() % 10_000)
            packageName != null -> 50_000 + abs((packageName + category.name).hashCode() % 10_000)
            category == AlertCategory.TEST -> 9_090
            else -> 60_000 + abs((category.name + title).hashCode() % 9_000)
        }

        val allowSoundNow = config.soundEnabled &&
            !isDeviceQuietOrDnd(context) &&
            (bypassQuietHours || SmartAlertsStore.canPlaySoundNow(context))

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .setOnlyAlertOnce(!allowSoundNow)
            .setSilent(!allowSoundNow)
            .setPriority(
                when (config.priority) {
                    NotificationPriorityLevel.LOW -> NotificationCompat.PRIORITY_LOW
                    NotificationPriorityLevel.DEFAULT -> NotificationCompat.PRIORITY_DEFAULT
                    NotificationPriorityLevel.HIGH -> NotificationCompat.PRIORITY_HIGH
                }
            )

        if (!config.vibrationEnabled) {
            builder.setVibrate(longArrayOf(0L))
        }

        if (isRoutineOrBreak) {
            val snoozeMins = config.snoozeMinutes
            val snoozeIntent = Intent(context, SmartAlertActionReceiver::class.java).apply {
                action = SmartAlertActionReceiver.ACTION_SNOOZE
                putExtra(SmartAlertActionReceiver.EXTRA_NOTIF_ID, notifId)
                putExtra(SmartAlertActionReceiver.EXTRA_TITLE, title)
                putExtra(SmartAlertActionReceiver.EXTRA_BODY, body)
                putExtra(SmartAlertActionReceiver.EXTRA_CATEGORY, category.name)
                putExtra(SmartAlertActionReceiver.EXTRA_ROUTINE_ID, routineId)
                putExtra(SmartAlertActionReceiver.EXTRA_SNOOZE_MIN, snoozeMins)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Snooze ${snoozeMins}m", snoozePi)

            if (routineId != null) {
                val doneIntent = Intent(context, SmartAlertActionReceiver::class.java).apply {
                    action = SmartAlertActionReceiver.ACTION_MARK_DONE
                    putExtra(SmartAlertActionReceiver.EXTRA_NOTIF_ID, notifId)
                    putExtra(SmartAlertActionReceiver.EXTRA_ROUTINE_ID, routineId)
                }
                val donePi = PendingIntent.getBroadcast(
                    context,
                    notifId + 2,
                    doneIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Done", donePi)
            }

            val dismissIntent = Intent(context, SmartAlertActionReceiver::class.java).apply {
                action = SmartAlertActionReceiver.ACTION_DISMISS
                putExtra(SmartAlertActionReceiver.EXTRA_NOTIF_ID, notifId)
            }
            val dismissPi = PendingIntent.getBroadcast(
                context,
                notifId + 3,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Dismiss", dismissPi)
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun sendTestNotification(context: Context, isRoutineSound: Boolean): Boolean {
        val config = SmartAlertsStore.getConfig(context)
        return deliverAlert(
            context = context,
            category = AlertCategory.TEST,
            title = if (isRoutineSound) "Test routine sound" else "Test screen-time alert",
            body = if (isRoutineSound) {
                "Your daily routine reminders will sound like ${config.routineAlertSound.label}."
            } else {
                "Your usage limit alerts will sound like ${config.usageAlertSound.label}."
            },
            soundOptionOverride = if (isRoutineSound) config.routineAlertSound else config.usageAlertSound,
            customUriOverride = if (isRoutineSound) config.routineCustomSoundUri else config.usageCustomSoundUri,
            bypassQuietHours = true
        )
    }
}
