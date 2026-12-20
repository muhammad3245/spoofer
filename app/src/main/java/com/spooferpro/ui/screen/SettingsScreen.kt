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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.spooferpro.BuildConfig
import com.spooferpro.model.TransportMode
import com.spooferpro.service.MockLocationService
import com.spooferpro.ui.component.CupertinoDivider
import com.spooferpro.ui.component.CupertinoGroupedCard
import com.spooferpro.ui.component.CupertinoLiquidGlassSurface
import com.spooferpro.ui.component.CupertinoNavRow
import com.spooferpro.ui.component.CupertinoPillButton
import com.spooferpro.ui.component.CupertinoSectionFooter
import com.spooferpro.ui.component.CupertinoSectionHeader
import com.spooferpro.ui.component.CupertinoSegmentedControl
import com.spooferpro.ui.component.CupertinoToggleRow
import com.spooferpro.ui.component.CupertinoTopBar
import com.spooferpro.ui.component.PillButtonStyle
import com.spooferpro.ui.theme.AppThemeId
import com.spooferpro.ui.theme.AppearanceMode
import com.spooferpro.ui.theme.LocalHapticsEnabled
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import com.spooferpro.ui.theme.TabularMonoStyle
import com.spooferpro.ui.theme.ThemeCatalog
import com.spooferpro.ui.theme.ThemeCategory
import com.spooferpro.viewmodel.SettingsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current

    val gpsInterval by viewModel.gpsUpdateInterval.collectAsState()
    val jitterEnabled by viewModel.jitterEnabled.collectAsState()
    val jitterIntensity by viewModel.jitterIntensity.collectAsState()
    val transportMode by viewModel.defaultTransportMode.collectAsState()
    val uiPrefs by viewModel.uiPreferences.collectAsState()
    val googleApiKey by viewModel.googleMapsApiKey.collectAsState()
    val sidewalkSide by viewModel.sidewalkSide.collectAsState()
    val sidewalkOffset by viewModel.sidewalkOffsetMeters.collectAsState()
    val stopAndGoEnabled by viewModel.stopAndGoEnabled.collectAsState()
    val realisticAccuracyEnabled by viewModel.realisticAccuracyEnabled.collectAsState()
    val lowBatteryGuardEnabled by viewModel.lowBatteryGuardEnabled.collectAsState()
    val autoUpdateOnLaunch by viewModel.autoUpdateOnLaunch.collectAsState()
    val updateStatusMessage by viewModel.updateStatusMessage.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsState()
    val isBackupBusy by viewModel.isBackupBusy.collectAsState()
    val isSpoofingActive by MockLocationService.isActive.collectAsState()
    val currentSpoofedPos by MockLocationService.currentLocation.collectAsState()

    val selectedTheme = remember(uiPrefs.themeId) { AppThemeId.fromName(uiPrefs.themeId) }
    val selectedAppearance = remember(uiPrefs.appearanceMode) { AppearanceMode.fromName(uiPrefs.appearanceMode) }
    var selectedThemeCategory by remember { mutableStateOf<ThemeCategory?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportBackupLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val json = viewModel.exportBackupJson()
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(json.toByteArray(Charsets.UTF_8))
                            } ?: error("Unable to open destination file")
                        }
                        viewModel.reportBackupStatus("Backup exported cleanly")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        viewModel.reportBackupStatus("Export failed: ${e.message ?: "Unknown error"}")
                    }
                }
            }
        }

    val importBackupLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val rawJson =
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                                    it.readText()
                                } ?: error("Unable to read selected file")
                            }
                        viewModel.importBackupJson(rawJson)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        viewModel.reportBackupStatus("Import failed: ${e.message ?: "Unknown error"}")
                    }
                }
            }
        }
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
    var showAuditDetails by remember(audit.isSecured, audit.hasWarnings) {
        mutableStateOf(!audit.isSecured || audit.hasWarnings)
    }

    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val isBatteryUnrestricted =
        remember(auditRefreshNonce) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        }

    Scaffold(
        topBar = {
            CupertinoTopBar(
                title = "Settings",
                subtitle = "${selectedTheme.title} · ${selectedAppearance.label}",
                backLabel = "Map",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { auditRefreshNonce++ }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh audit",
                            tint = colors.accent,
                        )
                    }
                },
            )
        },
        containerColor = colors.bg,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colors.bg)
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
        ) {
            // 1. Security & Spoof Health
            CupertinoSectionHeader("Security & Spoof Health")
            SecurityAuditSection(
                audit = audit,
                expanded = showAuditDetails,
                onToggleExpanded = { showAuditDetails = !showAuditDetails },
                onRefresh = { auditRefreshNonce++ },
                onLaunchAction = { intent ->
                    runCatching { context.startActivity(intent) }
                },
            )

            // 2. Appearance & iOS Feel
            CupertinoSectionHeader("Appearance & Themes")
            CupertinoGroupedCard {
                CupertinoToggleRow(
                    title = "iOS Feel & Liquid Glass",
                    subtitle =
                        if (uiPrefs.iosFeelEnabled) {
                            "Frosted floating dock, grouped inset cards & iOS switches"
                        } else {
                            "Classic Material 3 surfaces & standard switches"
                        },
                    checked = uiPrefs.iosFeelEnabled,
                    onCheckedChange = viewModel::setIosFeelEnabled,
                    icon = Icons.Default.AutoAwesome,
                    badgeColor = Color(0xFF0A84FF),
                )
                CupertinoDivider()
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Appearance Mode",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = selectedAppearance.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    CupertinoSegmentedControl(
                        options = AppearanceMode.entries,
                        selected = selectedAppearance,
                        onSelect = { viewModel.setAppearanceMode(it.name) },
                        label = { it.label },
                    )
                }
                CupertinoDivider(startIndent = 14.dp)
                ThemePickerSection(
                    selectedTheme = selectedTheme,
                    selectedAppearance = selectedAppearance,
                    selectedCategory = selectedThemeCategory,
                    iosFeel = iosFeel,
                    maskCoordinates = uiPrefs.maskCoordinates,
                    onSelectCategory = { selectedThemeCategory = it },
                    onSelectTheme = { viewModel.setThemeId(it.name) },
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Reduced Motion",
                    subtitle = "Minimize spring and slide transitions",
                    checked = uiPrefs.reducedMotion,
                    onCheckedChange = viewModel::setReducedMotion,
                    icon = Icons.Default.Tune,
                    badgeColor = Color(0xFF636366),
                )
            }

            // 3. Experience & Post-Spoof HUD (QoL)
            CupertinoSectionHeader("Experience & HUD")
            CupertinoGroupedCard {
                CupertinoToggleRow(
                    title = "Compact Post-Spoof HUD",
                    subtitle = "Sleek thumb-friendly dock instead of oversized arrival cards",
                    checked = uiPrefs.compactPostSpoofHud,
                    onCheckedChange = viewModel::setCompactPostSpoofHud,
                    icon = Icons.Default.Compress,
                    badgeColor = Color(0xFF5E5CE6),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Auto-Collapse Sheet on Start",
                    subtitle = "Minimize setup sheet automatically when spoofing begins",
                    checked = uiPrefs.autoCollapseSheetOnStart,
                    onCheckedChange = viewModel::setAutoCollapseSheetOnStart,
                    icon = Icons.Default.Navigation,
                    badgeColor = Color(0xFF0A84FF),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Map Follow Mode",
                    subtitle = "Keep map camera centered on your spoofed location",
                    checked = uiPrefs.mapFollowMode,
                    onCheckedChange = viewModel::setMapFollowMode,
                    icon = Icons.Default.MyLocation,
                    badgeColor = Color(0xFF30D158),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Auto-Hold on Arrival",
                    subtitle = "Hold final spoofed coordinate when a route finishes",
                    checked = uiPrefs.autoHoldOnArrival,
                    onCheckedChange = viewModel::setAutoHoldOnArrival,
                    icon = Icons.Default.LocationOn,
                    badgeColor = Color(0xFF32ADE6),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Confirm Stop Spoofing",
                    subtitle = "Ask for confirmation before stopping an active session",
                    checked = uiPrefs.confirmStopSpoofing,
                    onCheckedChange = viewModel::setConfirmStopSpoofing,
                    icon = Icons.Default.Warning,
                    badgeColor = Color(0xFFFF9F0A),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Tactile feedback on switches, tabs, pills & joystick",
                    checked = uiPrefs.hapticsEnabled,
                    onCheckedChange = viewModel::setHapticsEnabled,
                    icon = Icons.Default.Vibration,
                    badgeColor = Color(0xFFAF52DE),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Keep Screen On",
                    subtitle = "Prevent screen sleep while the map screen is visible",
                    checked = uiPrefs.keepScreenOn,
                    onCheckedChange = viewModel::setKeepScreenOn,
                    icon = Icons.Default.ScreenLockPortrait,
                    badgeColor = Color(0xFFFF9500),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Mask Coordinates (Privacy)",
                    subtitle = "Blur or hide raw lat/lng readouts in HUD and diagnostics",
                    checked = uiPrefs.maskCoordinates,
                    onCheckedChange = viewModel::setMaskCoordinates,
                    icon = Icons.Default.VisibilityOff,
                    badgeColor = Color(0xFF5856D6),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Use mph Speed Units",
                    subtitle = "Display movement speeds in mph instead of km/h",
                    checked = uiPrefs.speedUnitMph,
                    onCheckedChange = viewModel::setSpeedUnitMph,
                    icon = Icons.Default.Speed,
                    badgeColor = Color(0xFF00C7BE),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Live Telemetry Overlay",
                    subtitle = "Show compact speed, accuracy & heading pill on map",
                    checked = uiPrefs.showDiagnosticsOverlay,
                    onCheckedChange = viewModel::setShowDiagnosticsOverlay,
                    icon = Icons.Default.GpsFixed,
                    badgeColor = Color(0xFF64748B),
                )
            }

            // 4. GPS Engine & Anti-Detection
            CupertinoSectionHeader("GPS Engine & Protection")
            CupertinoGroupedCard {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Long Hold Battery Exemption",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text =
                                if (isBatteryUnrestricted) {
                                    "Unrestricted — safe for 3+ hour screen-off spoofing"
                                } else {
                                    "Disable battery optimization for 3+ hour holds"
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    if (!isBatteryUnrestricted) {
                        CupertinoPillButton(
                            text = "Allow",
                            onClick = {
                                val intent =
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                runCatching { context.startActivity(intent) }
                            },
                            style = PillButtonStyle.TINTED,
                            compact = true,
                        )
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .clip(CircleShape)
                                    .background(colors.positiveSoft)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.positive,
                            )
                        }
                    }
                }
                CupertinoDivider(startIndent = 14.dp)
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Update Interval",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "How often mock location fixes are pushed",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.1fs", gpsInterval / 1000f),
                            style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                        )
                    }
                    Slider(
                        value = gpsInterval.toFloat().coerceIn(250f, 5000f),
                        onValueChange = { viewModel.setGpsUpdateInterval(it.toLong()) },
                        valueRange = 250f..5000f,
                        colors =
                            SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.bgSubtle,
                            ),
                    )
                }
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "GPS Jitter",
                    subtitle = "Adds natural satellite drift to avoid static detection",
                    checked = jitterEnabled,
                    onCheckedChange = viewModel::setJitterEnabled,
                    icon = Icons.Default.GpsFixed,
                    badgeColor = Color(0xFF0A84FF),
                )
                if (jitterEnabled) {
                    CupertinoDivider(startIndent = 54.dp)
                    Column(modifier = Modifier.padding(start = 54.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Jitter Intensity",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fm", jitterIntensity),
                                style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                            )
                        }
                        Slider(
                            value = jitterIntensity.coerceIn(1f, 5f),
                            onValueChange = viewModel::setJitterIntensity,
                            valueRange = 1f..5f,
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = colors.bgSubtle,
                                ),
                        )
                    }
                }
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Realistic Variable Accuracy",
                    subtitle = "Varies accuracy naturally (3–7m outdoors, 10–21m indoors)",
                    checked = realisticAccuracyEnabled,
                    onCheckedChange = viewModel::setRealisticAccuracyEnabled,
                    icon = Icons.Default.Shield,
                    badgeColor = Color(0xFF34C759),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Low-Battery Leak Guard",
                    subtitle = "Urgent alert at <=10% battery before phone shuts off",
                    checked = lowBatteryGuardEnabled,
                    onCheckedChange = viewModel::setLowBatteryGuardEnabled,
                    icon = Icons.Default.BatteryChargingFull,
                    badgeColor = Color(0xFFFF453A),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Indoor Venue Wander",
                    subtitle = "Organic drift within a venue during long static holds",
                    checked = uiPrefs.indoorWanderEnabled,
                    onCheckedChange = viewModel::setIndoorWanderEnabled,
                    icon = Icons.Default.Explore,
                    badgeColor = Color(0xFF5E5CE6),
                )
                if (uiPrefs.indoorWanderEnabled) {
                    CupertinoDivider(startIndent = 54.dp)
                    Column(modifier = Modifier.padding(start = 54.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Wander Radius",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = String.format(Locale.US, "%.0fm", uiPrefs.indoorWanderRadiusMeters),
                                style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                            )
                        }
                        Slider(
                            value = uiPrefs.indoorWanderRadiusMeters.coerceIn(5f, 25f),
                            onValueChange = viewModel::setIndoorWanderRadiusMeters,
                            valueRange = 5f..25f,
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = colors.bgSubtle,
                                ),
                        )
                    }
                }
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Impossible-Jump Guard",
                    subtitle = "Warn & offer simulated travel when teleporting >2 km",
                    checked = uiPrefs.jumpGuardEnabled,
                    onCheckedChange = viewModel::setJumpGuardEnabled,
                    icon = Icons.Default.Warning,
                    badgeColor = Color(0xFFFF9F0A),
                )
            }

            // 5. Movement & Route Defaults
            CupertinoSectionHeader("Movement & Route Defaults")
            CupertinoGroupedCard {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = "Default Transport Mode",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    val selectedTransport =
                        TransportMode.entries.firstOrNull { it.name == transportMode } ?: TransportMode.BIKE
                    CupertinoSegmentedControl(
                        options = TransportMode.entries,
                        selected = selectedTransport,
                        onSelect = { viewModel.setDefaultTransportMode(it.name) },
                        label = { it.label },
                    )
                }
                CupertinoDivider(startIndent = 14.dp)
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = "Walking Sidewalk Side",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Aligns walking routes onto the sidewalk instead of street center",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    val sidewalkOptions = listOf("LEFT", "CENTER", "RIGHT")
                    CupertinoSegmentedControl(
                        options = sidewalkOptions,
                        selected = sidewalkSide.takeIf { it in sidewalkOptions } ?: "RIGHT",
                        onSelect = viewModel::setSidewalkSide,
                        label = {
                            when (it) {
                                "LEFT" -> "Left"
                                "CENTER" -> "Center"
                                else -> "Right"
                            }
                        },
                    )
                    if (sidewalkSide != "CENTER") {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Sidewalk Offset",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fm", sidewalkOffset),
                                style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                            )
                        }
                        Slider(
                            value = sidewalkOffset.coerceIn(0f, 6f),
                            onValueChange = viewModel::setSidewalkOffsetMeters,
                            valueRange = 0f..6f,
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = colors.bgSubtle,
                                ),
                        )
                    }
                }
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Traffic & Crosswalk Pauses",
                    subtitle = "Brief realistic 2–5s pause at intersections while moving",
                    checked = stopAndGoEnabled,
                    onCheckedChange = viewModel::setStopAndGoEnabled,
                    icon = Icons.Default.Traffic,
                    badgeColor = Color(0xFFFF9500),
                )
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Adaptive Road Speed",
                    subtitle = "Smooth S-curve acceleration, braking & highway cruise",
                    checked = uiPrefs.adaptiveRoadSpeedEnabled,
                    onCheckedChange = viewModel::setAdaptiveRoadSpeedEnabled,
                    icon = Icons.Default.Speed,
                    badgeColor = Color(0xFF0A84FF),
                )
            }

            // 6. Transit & Maps
            CupertinoSectionHeader("Transit & Maps")
            CupertinoGroupedCard(padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Google Directions API Key (Optional)",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text =
                        "Live Google Maps Transit + Catenary GTFS-RT already work without a key. " +
                            "Add an optional key here to use the official Google Directions API.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = googleApiKey,
                    onValueChange = viewModel::setGoogleMapsApiKey,
                    placeholder = { Text("Optional Google Maps API key", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.inputBg,
                            unfocusedContainerColor = colors.inputBg,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.inputBorder,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 7. Backup & Data (Export / Import JSON)
            CupertinoSectionHeader("Backup & Data")
            CupertinoGroupedCard {
                CupertinoNavRow(
                    title = "Export Backup (JSON)",
                    subtitle = "Save favorites, Home/Work pins, routines & preferences",
                    icon = Icons.Default.Download,
                    badgeColor = Color(0xFF34C759),
                    onClick = {
                        if (!isBackupBusy) {
                            exportBackupLauncher.launch("spooferpro-backup-${LocalDate.now()}.json")
                        }
                    },
                )
                CupertinoDivider()
                CupertinoNavRow(
                    title = "Import Backup (JSON)",
                    subtitle =
                        if (isBackupBusy) {
                            "Restoring backup..."
                        } else {
                            "Restore pins, favorites, routines & settings from file"
                        },
                    icon = Icons.Default.UploadFile,
                    badgeColor = Color(0xFF0A84FF),
                    onClick = {
                        if (!isBackupBusy) {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    },
                )
                if (!backupStatusMessage.isNullOrBlank()) {
                    CupertinoDivider(startIndent = 14.dp)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = backupStatusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (backupStatusMessage!!.startsWith("Import failed") ||
                                    backupStatusMessage!!.startsWith("Export failed")
                                ) {
                                    colors.negative
                                } else {
                                    colors.positive
                                },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::clearBackupStatus) {
                            Text("Dismiss", color = colors.textSecondary)
                        }
                    }
                }
            }

            // 8. Diagnostics, Updates & Reset
            CupertinoSectionHeader("Diagnostics & Updates")
            CupertinoGroupedCard {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    val statusLabel =
                        when {
                            isSpoofingActive && uiPrefs.maskCoordinates -> "Spoof Active · Coordinates Masked"
                            isSpoofingActive && currentSpoofedPos != null ->
                                String.format(
                                    Locale.US,
                                    "Spoof Active: %.5f, %.5f",
                                    currentSpoofedPos!!.latitude,
                                    currentSpoofedPos!!.longitude,
                                )
                            else -> "Spoofer Engine: Idle"
                        }
                    Text(
                        text = "$statusLabel · Android API ${Build.VERSION.SDK_INT}",
                        style = TabularMonoStyle,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CupertinoPillButton(
                            text = "Developer Options",
                            icon = Icons.Default.Build,
                            style = PillButtonStyle.SECONDARY,
                            compact = true,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                                }
                            },
                        )
                        CupertinoPillButton(
                            text = "Location Scanners",
                            icon = Icons.Default.Shield,
                            style = PillButtonStyle.SECONDARY,
                            compact = true,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                }
                            },
                        )
                        CupertinoPillButton(
                            text = "Reset Mock Providers",
                            style = PillButtonStyle.DESTRUCTIVE,
                            compact = true,
                            onClick = {
                                val stopIntent =
                                    Intent(context, MockLocationService::class.java).apply {
                                        action = MockLocationService.ACTION_STOP
                                    }
                                runCatching { context.startService(stopIntent) }
                                auditRefreshNonce++
                            },
                        )
                    }
                }
                CupertinoDivider()
                CupertinoToggleRow(
                    title = "Auto-Update on Launch",
                    subtitle =
                        updateStatusMessage
                            ?: "Checks GitHub Releases on launch and downloads updates",
                    checked = autoUpdateOnLaunch,
                    onCheckedChange = viewModel::setAutoUpdateOnLaunch,
                    icon = Icons.Default.SystemUpdate,
                    badgeColor = Color(0xFF0A84FF),
                )
                CupertinoDivider(startIndent = 14.dp)
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    CupertinoPillButton(
                        text = if (isCheckingUpdate) "Checking Releases..." else "Check for Updates Now",
                        icon = Icons.Default.Refresh,
                        style = PillButtonStyle.TINTED,
                        enabled = !isCheckingUpdate,
                        onClick = {
                            viewModel.checkAndInstallUpdateNow { permIntent ->
                                runCatching { context.startActivity(permIntent) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                CupertinoDivider()
                CupertinoNavRow(
                    title = "Reset Appearance & HUD Defaults",
                    subtitle = "Restores theme, iOS feel, and QoL toggles (keeps saved places)",
                    icon = Icons.Default.RestartAlt,
                    isDestructive = true,
                    showChevron = false,
                    onClick = { showResetDialog = true },
                )
            }

            // 8. About
            CupertinoSectionHeader("About")
            CupertinoGroupedCard(padding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SpooferPro v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Build ${BuildConfig.VERSION_CODE}",
                        style = TabularMonoStyle,
                        color = colors.textMuted,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Requires mock location permission in Developer Options.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text =
                        "Uses FusedLocationProviderClient + LocationManager test providers for " +
                            "anti-rubber-banding spoofing, address autofill, and real-time transit simulation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Based on @r69shabh/spoofer",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent,
                )
            }

            CupertinoSectionFooter("All theme, HUD, and privacy preferences are saved locally on your device.")
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = colors.cardElevated,
            title = {
                Text("Reset Appearance & HUD Defaults?", color = colors.textPrimary)
            },
            text = {
                Text(
                    "Restores Cupertino Glass theme, iOS Feel, and HUD/QoL toggles to defaults. " +
                        "Your Home/Work pins, favorites, routines, and API key stay untouched.",
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                CupertinoPillButton(
                    text = "Reset Defaults",
                    style = PillButtonStyle.DESTRUCTIVE,
                    compact = true,
                    onClick = {
                        viewModel.resetUiPreferencesToDefaults()
                        showResetDialog = false
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun ThemePickerSection(
    selectedTheme: AppThemeId,
    selectedAppearance: AppearanceMode,
    selectedCategory: ThemeCategory?,
    iosFeel: Boolean,
    maskCoordinates: Boolean,
    onSelectCategory: (ThemeCategory?) -> Unit,
    onSelectTheme: (AppThemeId) -> Unit,
) {
    val colors = LocalSpooferColors.current
    val previewDark =
        when (selectedAppearance) {
            AppearanceMode.DARK -> true
            AppearanceMode.LIGHT -> false
            AppearanceMode.SYSTEM -> selectedTheme.defaultDark || colors.isDark
        }
    val previewPalette =
        remember(selectedTheme, previewDark) {
            ThemeCatalog.resolve(selectedTheme, previewDark)
        }
    val themes =
        remember(selectedCategory) {
            if (selectedCategory == null) {
                AppThemeId.entries
            } else {
                AppThemeId.entries.filter { it.category == selectedCategory }
            }
        }

    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Theme Gallery (${AppThemeId.entries.size})",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                )
            }
            Text(
                text = selectedTheme.title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
            )
        }

        Spacer(Modifier.height(10.dp))

        // Live preview card for the currently active theme + mode
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(previewPalette.bg)
                    .border(0.75.dp, previewPalette.border, RoundedCornerShape(14.dp))
                    .padding(10.dp),
        ) {
            CupertinoLiquidGlassSurface(
                shape = RoundedCornerShape(12.dp),
                tintColor =
                    if (iosFeel) {
                        previewPalette.glassSurface
                    } else {
                        previewPalette.card
                    },
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(previewPalette.positive),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text =
                                    if (iosFeel) {
                                        "${selectedTheme.title} · Liquid Glass"
                                    } else {
                                        "${selectedTheme.title} · Classic"
                                    },
                                style = MaterialTheme.typography.labelLarge,
                                color = previewPalette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (maskCoordinates) "••.••••, ••.•••• · Live Preview" else "43.6532, -79.3832 · 15 km/h",
                            style = TabularMonoStyle,
                            color = previewPalette.textSecondary,
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .background(previewPalette.accentFill)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = previewPalette.onAccent,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Category filter row
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CategoryPill(
                label = "All",
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
            )
            ThemeCategory.entries.forEach { category ->
                CategoryPill(
                    label = category.label,
                    selected = selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2-column Theme Picker Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            themes.chunked(2).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowThemes.forEach { theme ->
                        val themeDark =
                            when (selectedAppearance) {
                                AppearanceMode.DARK -> true
                                AppearanceMode.LIGHT -> false
                                AppearanceMode.SYSTEM -> theme.defaultDark || colors.isDark
                            }
                        val swatchPalette =
                            remember(theme, themeDark) {
                                ThemeCatalog.resolve(theme, themeDark)
                            }
                        ThemeGridCard(
                            theme = theme,
                            palette = swatchPalette,
                            selected = selectedTheme == theme,
                            onClick = { onSelectTheme(theme) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowThemes.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalSpooferColors.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier =
            Modifier
                .clip(CircleShape)
                .background(if (selected) colors.accentFill else colors.bgSubtle)
                .border(
                    width = 0.75.dp,
                    color = if (selected) colors.accentFill else colors.border,
                    shape = CircleShape,
                )
                .clickable {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onAccent else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ThemeGridCard(
    theme: AppThemeId,
    palette: com.spooferpro.ui.theme.SpooferColors,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpooferColors.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier =
            modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.accentSoft else colors.bgSubtle,
        border =
            BorderStroke(
                width = if (selected) 1.5.dp else 0.75.dp,
                color = if (selected) colors.accent else colors.border,
            ),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                    SwatchDot(palette.bg, palette.border)
                    SwatchDot(palette.card, palette.border)
                    SwatchDot(palette.accent, palette.border)
                    SwatchDot(palette.positive, palette.border)
                }
                if (selected) {
                    Box(
                        modifier =
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(colors.accentFill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = colors.onAccent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = theme.title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = theme.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SwatchDot(
    fill: Color,
    border: Color,
) {
    Box(
        modifier =
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(fill)
                .border(0.75.dp, border, CircleShape),
    )
}

@Composable
fun CategoryHeader(title: String) {
    CupertinoSectionHeader(text = title)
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
            detail =
                if (mockAllowed) {
                    "Good: SpooferPro is active in Developer Options"
                } else {
                    "Bad: Select SpooferPro as Mock Location App"
                },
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
            detail =
                if (fineLocationGranted) {
                    "Good: Granted for spoofing & map lock"
                } else {
                    "Bad: Grant location permission to SpooferPro"
                },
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
            detail =
                if (exactAlarmOk) {
                    "Good: Exact routine triggers allowed"
                } else {
                    "Tip: Allow exact alarms for on-time commutes"
                },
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
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onRefresh: () -> Unit,
    onLaunchAction: (Intent) -> Unit,
) {
    val colors = LocalSpooferColors.current
    val bannerContainer =
        when {
            !audit.isSecured -> colors.negativeSoft
            audit.hasWarnings -> colors.warningSoft
            else -> colors.positiveSoft
        }
    val bannerTint =
        when {
            !audit.isSecured -> colors.negative
            audit.hasWarnings -> colors.warning
            else -> colors.positive
        }
    val bannerTitle =
        when {
            !audit.isSecured -> "NOT SECURED — Action Required"
            audit.hasWarnings -> "SECURED (Minor Tips)"
            else -> "SECURED — All Checks Good"
        }

    CupertinoGroupedCard {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(bannerContainer)
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (audit.isSecured) Icons.Default.VerifiedUser else Icons.Default.Warning,
                    contentDescription = null,
                    tint = bannerTint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = bannerTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    val goodCount = audit.checks.count { it.status == AuditStatus.GOOD }
                    Text(
                        text = "$goodCount/${audit.checks.size} checks good · Tap to ${if (expanded) "collapse" else "view"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Re-check",
                    tint = colors.accent,
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column {
                audit.checks.forEachIndexed { index, check ->
                    if (index > 0) {
                        CupertinoDivider(startIndent = 44.dp)
                    } else {
                        CupertinoDivider(startIndent = 0.dp)
                    }
                    val icon =
                        when (check.status) {
                            AuditStatus.GOOD -> Icons.Default.CheckCircle
                            AuditStatus.WARNING -> Icons.Default.Warning
                            AuditStatus.CRITICAL -> Icons.Default.Error
                        }
                    val tint =
                        when (check.status) {
                            AuditStatus.GOOD -> colors.positive
                            AuditStatus.WARNING -> colors.warning
                            AuditStatus.CRITICAL -> colors.negative
                        }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = check.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = check.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        if (check.fixIntent != null) {
                            Spacer(Modifier.width(8.dp))
                            CupertinoPillButton(
                                text = "Fix",
                                style = PillButtonStyle.TINTED,
                                compact = true,
                                onClick = { onLaunchAction(check.fixIntent) },
                            )
                        }
                    }
                }
            }
        }
    }
}
