package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ai.configureAppCheck
import com.example.alerts.RoutineAlarmScheduler
import com.example.alerts.SmartAlertsStore
import com.example.alerts.SmartNotificationManager
import com.example.focus.FocusCompleteReceiver
import com.example.notifications.ReminderScheduler
import com.example.ui.AppContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must execute before setContent, ViewModels, or any Firebase operations.
        configureAppCheck(this, intent)
        ReminderScheduler.ensureChannel(this)
        FocusCompleteReceiver.ensureChannel(this)
        SmartAlertsStore.ensureLoaded(this)
        val alertsConfig = SmartAlertsStore.getConfig(this)
        SmartNotificationManager.ensureChannel(this, isRoutine = false, config = alertsConfig)
        SmartNotificationManager.ensureChannel(this, isRoutine = true, config = alertsConfig)
        RoutineAlarmScheduler.rescheduleAll(this)
        enableEdgeToEdge()
        setContent {
            AppContent()
        }
    }
}
