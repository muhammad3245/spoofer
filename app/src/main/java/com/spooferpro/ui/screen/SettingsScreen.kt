package com.spooferpro.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.spooferpro.model.TransportMode
import com.spooferpro.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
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

            CategoryHeader("About")
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(
                    "SpooferPro v1.4.1",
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
