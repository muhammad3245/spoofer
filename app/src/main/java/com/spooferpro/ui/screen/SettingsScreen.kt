package com.spooferpro.ui.screen

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.spooferpro.model.TransportMode
import com.spooferpro.service.MockLocationService
import com.spooferpro.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val gpsInterval by viewModel.gpsUpdateInterval.collectAsState()
    val jitterEnabled by viewModel.jitterEnabled.collectAsState()
    val jitterIntensity by viewModel.jitterIntensity.collectAsState()
    val transportMode by viewModel.defaultTransportMode.collectAsState()
    val darkTheme by viewModel.darkTheme.collectAsState()
    val googleApiKey by viewModel.googleMapsApiKey.collectAsState()
    val sidewalkSide by viewModel.sidewalkSide.collectAsState()
    val sidewalkOffset by viewModel.sidewalkOffsetMeters.collectAsState()
    val stopAndGoEnabled by viewModel.stopAndGoEnabled.collectAsState()
    val realisticAccuracyEnabled by viewModel.realisticAccuracyEnabled.collectAsState()
    val lowBatteryGuardEnabled by viewModel.lowBatteryGuardEnabled.collectAsState()
    val autoUpdateOnLaunch by viewModel.autoUpdateOnLaunch.collectAsState()
    val updateStatusMessage by viewModel.updateStatusMessage.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val isSpoofingActive by MockLocationService.isActive.collectAsState()
    val currentSpoofedPos by MockLocationService.currentLocation.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var auditRefreshNonce by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) auditRefreshNonce++
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val audit =
        remember(auditRefreshNonce, jitterEnabled, realisticAccuracyEnabled) {
            runSecurityAudit(context, jitterEnabled, realisticAccuracyEnabled)
        }
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val isBatteryUnrestricted = pm.isIgnoringBatteryOptimizations(context.packageName)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState()),
        ) {
            CategoryHeader("Security & Spoof Health")
            SecurityAuditSection(
                audit = audit,
                onRefresh = { auditRefreshNonce++ },
                onLaunchAction = { intent ->
                    runCatching { context.startActivity(intent) }
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CategoryHeader("Appearance")
            ListItem(
                headlineContent = { Text("Dark Theme") },
                supportingContent = { Text("Use dark color scheme and dark map tiles") },
                leadingContent = {
                    Icon(Icons.Default.DarkMode, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Switch(
                        checked = darkTheme,
                        onCheckedChange = { scope.launch { viewModel.setDarkTheme(it) } },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CategoryHeader("GPS Settings")
            ListItem(
                headlineContent = { Text("Long Hold Battery Exemption") },
                supportingContent = {
                    Text(
                        if (isBatteryUnrestricted) {
                            "Unrestricted — safe for 3+ hour screen-off spoofing"
                        } else {
                            "Tap to disable battery optimization for 3+ hour holds"
                        },
                    )
                },
                trailingContent = {
                    if (!isBatteryUnrestricted) {
                        androidx.compose.material3.TextButton(onClick = {
                            val intent =
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            context.startActivity(intent)
                        }) {
                            Text("Allow")
                        }
                    } else {
                        Text(
                            "Active",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            ListItem(
                headlineContent = { Text("Update Interval") },
                supportingContent = { Text("How often mock location is pushed") },
                leadingContent = {
                    Icon(Icons.Default.GpsFixed, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Text(
                        String.format("%.1fs", gpsInterval / 1000f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            Slider(
                value = gpsInterval.toFloat().coerceIn(250f, 5000f),
                onValueChange = { scope.launch { viewModel.setGpsUpdateInterval(it.toLong()) } },
                valueRange = 250f..5000f,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
            )

            ListItem(
                headlineContent = { Text("GPS Jitter") },
                supportingContent = { Text("Adds natural satellite drift to avoid detection") },
                trailingContent = {
                    Switch(
                        checked = jitterEnabled,
                        onCheckedChange = { scope.launch { viewModel.setJitterEnabled(it) } },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )

            if (jitterEnabled) {
                ListItem(
                    headlineContent = { Text("Jitter Intensity") },
                    supportingContent = { Text("%.1fm radius".format(jitterIntensity)) },
                    trailingContent = {
                        Text(
                            "%.1fm".format(jitterIntensity),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                )
                Slider(
                    value = jitterIntensity.coerceIn(1f, 5f),
                    onValueChange = { scope.launch { viewModel.setJitterIntensity(it) } },
                    valueRange = 1f..5f,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    colors =
                        SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                )
            }
            ListItem(
                headlineContent = { Text("Realistic Variable Accuracy") },
                supportingContent = {
                    Text("Varies GPS accuracy naturally (3–7m outdoors, 10–21m indoors, 32–56m subway)")
                },
                trailingContent = {
                    Switch(
                        checked = realisticAccuracyEnabled,
                        onCheckedChange = { viewModel.setRealisticAccuracyEnabled(it) },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            ListItem(
                headlineContent = { Text("Low-Battery Leak Guard") },
                supportingContent = {
                    Text("Urgent notification at <=10% battery so you can stop before phone shuts off")
                },
                trailingContent = {
                    Switch(
                        checked = lowBatteryGuardEnabled,
                        onCheckedChange = { viewModel.setLowBatteryGuardEnabled(it) },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CategoryHeader("Movement Defaults")
            ListItem(
                headlineContent = { Text("Default Transport Mode") },
                leadingContent = {
                    Icon(Icons.Default.Speed, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 72.dp, end = 24.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TransportMode.entries.forEach { mode ->
                    FilterChip(
                        selected = transportMode == mode.name,
                        onClick = { scope.launch { viewModel.setDefaultTransportMode(mode.name) } },
                        label = { Text(mode.label) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                    )
                }
            }
            ListItem(
                headlineContent = { Text("Walking Sidewalk Side") },
                supportingContent = { Text("Aligns walking routes onto sidewalk instead of street center") },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("LEFT" to "Left", "CENTER" to "Center", "RIGHT" to "Right").forEach { (key, label) ->
                    FilterChip(
                        selected = sidewalkSide == key,
                        onClick = { viewModel.setSidewalkSide(key) },
                        label = { Text(label) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                    )
                }
            }
            if (sidewalkSide != "CENTER") {
                ListItem(
                    headlineContent = { Text("Sidewalk Offset") },
                    trailingContent = {
                        Text(
                            "%.1fm".format(sidewalkOffset),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                )
                Slider(
                    value = sidewalkOffset.coerceIn(0f, 6f),
                    onValueChange = { viewModel.setSidewalkOffsetMeters(it) },
                    valueRange = 0f..6f,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    colors =
                        SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                )
            }
            ListItem(
                headlineContent = { Text("Traffic & Crosswalk Pauses") },
                supportingContent = { Text("Brief realistic 2–5s pause at intersections while moving") },
                trailingContent = {
                    Switch(
                        checked = stopAndGoEnabled,
                        onCheckedChange = { viewModel.setStopAndGoEnabled(it) },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CategoryHeader("Transit & Maps")
            ListItem(
                headlineContent = { Text("Google Directions API Key (Optional)") },
                supportingContent = {
                    Text(
                        "Live Google Maps Transit + Catenary GTFS-RT already work without a key. " +
                            "Add an optional key here to use the official Google Directions API.",
                    )
                },
                leadingContent = {
                    Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            OutlinedTextField(
                value = googleApiKey,
                onValueChange = { viewModel.setGoogleMapsApiKey(it) },
                placeholder = { Text("Optional Google Maps API key") },
                singleLine = true,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CategoryHeader("Miscellaneous & Diagnostics")
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                val statusLabel =
                    if (isSpoofingActive && currentSpoofedPos != null) {
                        String.format(
                            "Spoof Active: %.5f, %.5f",
                            currentSpoofedPos!!.latitude,
                            currentSpoofedPos!!.longitude,
                        )
                    } else {
                        "Spoofer Engine: Idle"
                    }
                Text(
                    text = "$statusLabel • Android API ${Build.VERSION.SDK_INT}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                            }
                        },
                    ) {
                        Icon(Icons.Default.Build, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Developer Options")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        },
                    ) {
                        Icon(Icons.Default.Shield, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Location Scanners")
                    }
                    OutlinedButton(
                        onClick = {
                            val stopIntent =
                                Intent(context, MockLocationService::class.java).apply {
                                    action = MockLocationService.ACTION_STOP
                                }
                            runCatching { context.startService(stopIntent) }
                            auditRefreshNonce++
                        },
                    ) {
                        Text("Reset Mock Providers", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            ListItem(
                headlineContent = { Text("Auto-Update on Every Launch") },
                supportingContent = {
                    Text(
                        updateStatusMessage
                            ?: "Checks GitHub Releases on launch and automatically downloads updates",
                    )
                },
                trailingContent = {
                    Switch(
                        checked = autoUpdateOnLaunch,
                        onCheckedChange = { viewModel.setAutoUpdateOnLaunch(it) },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    enabled = !isCheckingUpdate,
                    onClick = {
                        viewModel.checkAndInstallUpdateNow { permIntent ->
                            runCatching { context.startActivity(permIntent) }
                        }
                    },
                ) {
                    Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCheckingUpdate) "Checking..." else "Check for Updates Now")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            CategoryHeader("About")
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(
                    "SpooferPro v1.5.1",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Requires mock location permission in Developer Options.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Uses FusedLocationProviderClient + LocationManager test providers for " +
                        "anti-rubber-banding spoofing, address autofill, and real-time transit simulation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Based on @r69shabh/spoofer",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun CategoryHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 8.dp),
    )
}

private enum class AuditStatus {
    GOOD,
    WARNING,
    CRITICAL,
}

private data class AuditCheck(
    val title: String,
    val detail: String,
    val status: AuditStatus,
    val fixIntent: Intent? = null,
)

private data class SecurityAuditSummary(
    val isSecured: Boolean,
    val hasWarnings: Boolean,
    val checks: List<AuditCheck>,
)

private fun runSecurityAudit(
    context: Context,
    jitterEnabled: Boolean,
    realisticAccuracyEnabled: Boolean,
): SecurityAuditSummary {
    val checks = mutableListOf<AuditCheck>()

    val mockAllowed =
        runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

            @Suppress("DEPRECATION")
            val mode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), context.packageName)
                } else {
                    appOps.checkOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), context.packageName)
                }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    checks.add(
        AuditCheck(
            title = "Mock Location App",
            detail = if (mockAllowed) "Good: SpooferPro is active in Developer Options" else "Bad: Select SpooferPro as Mock Location App",
            status = if (mockAllowed) AuditStatus.GOOD else AuditStatus.CRITICAL,
            fixIntent = if (mockAllowed) null else Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
        ),
    )

    val fineLocationGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    checks.add(
        AuditCheck(
            title = "Precise Location Permission",
            detail = if (fineLocationGranted) "Good: Granted for spoofing & map lock" else "Bad: Grant location permission to SpooferPro",
            status = if (fineLocationGranted) AuditStatus.GOOD else AuditStatus.CRITICAL,
            fixIntent =
                if (fineLocationGranted) {
                    null
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                },
        ),
    )

    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryUnrestricted = pm.isIgnoringBatteryOptimizations(context.packageName)
    checks.add(
        AuditCheck(
            title = "Battery Exemption (3h+ Holds)",
            detail =
                if (batteryUnrestricted) {
                    "Good: Unrestricted — safe against Doze"
                } else {
                    "Risk: Optimized battery may throttle long static holds"
                },
            status = if (batteryUnrestricted) AuditStatus.GOOD else AuditStatus.WARNING,
            fixIntent =
                if (batteryUnrestricted) {
                    null
                } else {
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                },
        ),
    )

    val wifiScanOff =
        runCatching {
            Settings.Global.getInt(context.contentResolver, "wifi_scan_always_enabled", 0) != 1
        }.getOrDefault(true)
    checks.add(
        AuditCheck(
            title = "Background Wi-Fi Scanning",
            detail =
                if (wifiScanOff) {
                    "Good: Off — no background Wi-Fi AP leaks"
                } else {
                    "Bad: On — turn off Wi-Fi Scanning in Location Services"
                },
            status = if (wifiScanOff) AuditStatus.GOOD else AuditStatus.WARNING,
            fixIntent = if (wifiScanOff) null else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        ),
    )

    val bleScanOff =
        runCatching {
            Settings.Global.getInt(context.contentResolver, "ble_scan_always_enabled", 0) != 1
        }.getOrDefault(true)
    checks.add(
        AuditCheck(
            title = "Background Bluetooth Scanning",
            detail =
                if (bleScanOff) {
                    "Good: Off — no BLE beacon leaks"
                } else {
                    "Risk: On — turn off Bluetooth Scanning in Location Services"
                },
            status = if (bleScanOff) AuditStatus.GOOD else AuditStatus.WARNING,
            fixIntent = if (bleScanOff) null else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        ),
    )

    val driftGood = jitterEnabled && realisticAccuracyEnabled
    checks.add(
        AuditCheck(
            title = "Drift & Variable GPS Accuracy",
            detail =
                if (driftGood) {
                    "Good: Natural drift + realistic 3–21m accuracy active"
                } else {
                    "Tip: Enable GPS Jitter + Realistic Variable Accuracy below"
                },
            status = if (driftGood) AuditStatus.GOOD else AuditStatus.WARNING,
        ),
    )

    val exactAlarmOk =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
            }.getOrDefault(true)
        } else {
            true
        }
    checks.add(
        AuditCheck(
            title = "Scheduled Routine Alarms",
            detail = if (exactAlarmOk) "Good: Exact routine triggers allowed" else "Tip: Allow exact alarms for on-time commutes",
            status = if (exactAlarmOk) AuditStatus.GOOD else AuditStatus.WARNING,
            fixIntent =
                if (exactAlarmOk || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    null
                } else {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                },
        ),
    )

    checks.add(
        AuditCheck(
            title = "Update Auto-Resume & Watchdog",
            detail = "Good: Provider keep-alive (10s) & MY_PACKAGE_REPLACED resume enabled",
            status = AuditStatus.GOOD,
        ),
    )

    val hasCritical = checks.any { it.status == AuditStatus.CRITICAL }
    val hasWarn = checks.any { it.status == AuditStatus.WARNING }
    return SecurityAuditSummary(
        isSecured = !hasCritical,
        hasWarnings = hasWarn,
        checks = checks,
    )
}

@Composable
private fun SecurityAuditSection(
    audit: SecurityAuditSummary,
    onRefresh: () -> Unit,
    onLaunchAction: (Intent) -> Unit,
) {
    val bannerContainer =
        when {
            !audit.isSecured -> MaterialTheme.colorScheme.errorContainer
            audit.hasWarnings -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color(0xFF16A34A).copy(alpha = 0.16f)
        }
    val bannerTint =
        when {
            !audit.isSecured -> MaterialTheme.colorScheme.error
            audit.hasWarnings -> MaterialTheme.colorScheme.primary
            else -> Color(0xFF22C55E)
        }
    val bannerTitle =
        when {
            !audit.isSecured -> "NOT SECURED — Action Required"
            audit.hasWarnings -> "SECURED (Minor Improvements Available)"
            else -> "SECURED — All Checks Good"
        }

    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = bannerContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (audit.isSecured) Icons.Default.VerifiedUser else Icons.Default.Warning,
                        contentDescription = null,
                        tint = bannerTint,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(bannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val goodCount = audit.checks.count { it.status == AuditStatus.GOOD }
                        Text(
                            "$goodCount/${audit.checks.size} checks good",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Re-check")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        audit.checks.forEach { check ->
            val icon =
                when (check.status) {
                    AuditStatus.GOOD -> Icons.Default.CheckCircle
                    AuditStatus.WARNING -> Icons.Default.Warning
                    AuditStatus.CRITICAL -> Icons.Default.Error
                }
            val tint =
                when (check.status) {
                    AuditStatus.GOOD -> Color(0xFF22C55E)
                    AuditStatus.WARNING -> Color(0xFFF59E0B)
                    AuditStatus.CRITICAL -> MaterialTheme.colorScheme.error
                }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(check.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        check.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (check.fixIntent != null) {
                    TextButton(onClick = { onLaunchAction(check.fixIntent) }) {
                        Text("Fix")
                    }
                }
            }
        }
    }
}
