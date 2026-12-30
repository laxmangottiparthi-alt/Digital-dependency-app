package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ai.configureAppCheck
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
        enableEdgeToEdge()
        setContent {
            AppContent()
        }
    }
}
