package com.spooferpro.ui.component

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors

@Composable
fun MockLocationSetupDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current

    val launchDeveloperSettings = {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        val launched = runCatching { context.startActivity(devIntent) }.isSuccess
        if (!launched) {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    if (iosFeel) {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.cardElevated,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, colors.border),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                ) {
                    Text(
                        text = "Setup Required",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Enable mock location access in Android Developer Options to start spoofing:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    CupertinoGroupedCard(subtle = true, padding = 12.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "1. Enable Developer Options",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "2. Open Select mock location app",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "3. Choose SpooferPro",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CupertinoPillButton(
                            text = "Later",
                            onClick = onDismiss,
                            style = PillButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        CupertinoPillButton(
                            text = "Developer Options",
                            onClick = launchDeveloperSettings,
                            style = PillButtonStyle.PRIMARY,
                            modifier = Modifier.weight(1.35f),
                        )
                    }
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.cardElevated,
            title = {
                Text(
                    "Setup Required",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                )
            },
            text = {
                Column {
                    Text(
                        "To use location spoofing, you need to:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("1. Enable Developer Options", style = MaterialTheme.typography.bodyMedium)
                    Text("2. Go to Select mock location app", style = MaterialTheme.typography.bodyMedium)
                    Text("3. Choose this app", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = launchDeveloperSettings) {
                    Text("Open Developer Options")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Skip")
                }
            },
        )
    }
}
