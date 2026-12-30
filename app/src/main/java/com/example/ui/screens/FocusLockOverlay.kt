package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.BalanceAnalytics
import com.example.focus.FocusLockManager
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.ScoreRing
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.FocusTimerState
import com.example.usage.UsageStatsCollector

@Composable
fun FocusLockOverlay(
    focusState: FocusTimerState,
    onUnlockedEarly: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = BalanceTheme.extended
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showFallbackUnlockDialog by remember { mutableStateOf(false) }

    // Block back navigation while the focus lock overlay is active.
    BackHandler(enabled = true) {
        statusNotice = "Use your screen lock to unlock early before the timer finishes."
    }

    val confirmLockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            statusNotice = null
            onUnlockedEarly()
        } else {
            statusNotice = "Unlock canceled — staying focused!"
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_lock_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            BalanceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                containerColor = ext.softPanelBg,
                borderColor = ext.softPanelBorder,
                contentPadding = 24.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.Lock,
                        tint = MaterialTheme.colorScheme.primary,
                        backgroundColor = ext.violetBg,
                        size = 48.dp
                    )
                    EyebrowText("FOCUS LOCK ACTIVE")
                    Text(
                        text = "Stay focused",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    ScoreRing(
                        progress = focusState.progress,
                        centerValue = BalanceAnalytics.formatTimer(focusState.remainingSeconds),
                        centerLabel = "Remaining",
                        size = 186.dp,
                        strokeWidth = 14.dp
                    )
                    if (focusState.lockedEndMillis > 0L) {
                        Text(
                            text = "Unlocks automatically at ${UsageStatsCollector.formatTimeOfDay(focusState.lockedEndMillis)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = if (focusState.isDeviceSecure) {
                            "To open or pause before time is over, confirm your device screen lock (PIN, pattern, password, or biometric)."
                        } else {
                            "No Android screen lock is set up on this device. Set a PIN, pattern, or password in Android Settings for strict lock protection."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    statusNotice?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = {
                            val intent = FocusLockManager.createConfirmCredentialIntent(context)
                            if (intent != null) {
                                confirmLockLauncher.launch(intent)
                            } else {
                                showFallbackUnlockDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("focus_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (focusState.isDeviceSecure) "Unlock with screen lock" else "End focus early"
                        )
                    }
                }
            }
        }
    }

    if (showFallbackUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showFallbackUnlockDialog = false },
            title = { Text("End focus session early?") },
            text = {
                Text("This device has no screen lock configured. Add a PIN, pattern, or password in Android Settings to require credential verification here.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFallbackUnlockDialog = false
                        onUnlockedEarly()
                    },
                    modifier = Modifier.testTag("focus_fallback_unlock_confirm")
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFallbackUnlockDialog = false }) {
                    Text("Keep focusing")
                }
            }
        )
    }
}
