package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BalanceTheme
import com.example.usage.UsageStatsCollector

@Composable
fun PermissionSetupDialog(
    hasPermission: Boolean,
    onDismiss: () -> Unit,
    onRefreshCheck: () -> Unit
) {
    val context = LocalContext.current
    val ext = BalanceTheme.extended

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (hasPermission) Icons.Rounded.CheckCircle else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = if (hasPermission) ext.productiveColor else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (hasPermission) "Usage Access Granted" else "Usage Access Setup",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasPermission) {
                        "Digital Dependency can now read daily app durations, session timestamps, and launch counts using Android's official UsageStatsManager."
                    } else {
                        "To analyze daily screen time and usage patterns, Android requires you to explicitly enable Usage Access in system settings. When you return, the app automatically detects access and syncs — no data is ever invented while disabled."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = ext.learningColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "We only collect app duration, launch count, and category summaries. Never passwords, messages, keystrokes, or private app content.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (hasPermission) {
                Button(
                    onClick = {
                        onRefreshCheck()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("permission_sync_now_button")
                ) {
                    Text("Sync now")
                }
            } else {
                Button(
                    onClick = {
                        UsageStatsCollector.openUsageAccessSettings(context)
                    },
                    modifier = Modifier.testTag("open_usage_settings_button")
                ) {
                    Text("Open Settings")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (hasPermission) "Close" else "Maybe later")
            }
        }
    )
}
