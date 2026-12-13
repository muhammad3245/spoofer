package com.spooferpro

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.spooferpro.data.AppUpdateManager
import com.spooferpro.data.LocationLinkParser
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.TransitSessionHolder
import com.spooferpro.data.UpdateCheckResult
import com.spooferpro.navigation.NavGraph
import com.spooferpro.service.MockLocationService
import com.spooferpro.ui.theme.SpooferTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import java.io.File
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var prefsDataStore: PreferencesDataStore

    @Inject
    lateinit var transitSessionHolder: TransitSessionHolder

    @Inject
    lateinit var appUpdateManager: AppUpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleLocationIntent(intent)

        setContent {
            val darkTheme by prefsDataStore.darkTheme
                .collectAsState(initial = true)

            SpooferTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    RequestPermissions()
                    LaunchAutoUpdater(prefsDataStore, appUpdateManager)
                    NavGraph()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLocationIntent(intent)
    }

    private fun handleLocationIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(MockLocationService.EXTRA_CHANGE_DESTINATION, false)) {
            intent.removeExtra(MockLocationService.EXTRA_CHANGE_DESTINATION)
            transitSessionHolder.requestChangeDestination()
            startService(
                Intent(this, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_CONFIRM_KEEP_SPOOFING
                },
            )
            return
        }
        val candidateText =
            when (intent.action) {
                Intent.ACTION_VIEW -> intent.dataString
                Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                else -> null
            } ?: return
        LocationLinkParser.parse(candidateText)?.let { parsed ->
            transitSessionHolder.postSharedLocation(parsed)
        }
    }
}

@Composable
private fun LaunchAutoUpdater(
    prefsDataStore: PreferencesDataStore,
    appUpdateManager: AppUpdateManager,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var availableUpdate by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }
    var dismissedThisLaunch by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, downloadedApk, needsInstallPermission) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME &&
                    needsInstallPermission &&
                    downloadedApk != null &&
                    appUpdateManager.canRequestInstalls()
                ) {
                    needsInstallPermission = false
                    appUpdateManager.launchApkInstaller(downloadedApk!!)
                    dismissedThisLaunch = true
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val enabled = runCatching { prefsDataStore.autoUpdateOnLaunch.first() }.getOrDefault(true)
        if (!enabled) return@LaunchedEffect
        val check = appUpdateManager.checkForUpdate()
        if (check is UpdateCheckResult.UpdateAvailable) {
            availableUpdate = check
            val url = check.apkDownloadUrl
            if (url != null) {
                isDownloading = true
                downloadProgress = 0f
                val file =
                    appUpdateManager.downloadApk(url, check.versionTag) { prog ->
                        downloadProgress = prog
                    }
                isDownloading = false
                downloadedApk = file
                if (file != null && !dismissedThisLaunch) {
                    if (appUpdateManager.canRequestInstalls()) {
                        appUpdateManager.launchApkInstaller(file)
                    } else {
                        needsInstallPermission = true
                    }
                }
            }
        }
    }

    val update = availableUpdate ?: return
    if (dismissedThisLaunch) return

    AlertDialog(
        onDismissRequest = { dismissedThisLaunch = true },
        title = { Text("Update Available: ${update.versionTag}") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                when {
                    isDownloading -> {
                        Text("Downloading latest APK automatically (${(downloadProgress * 100).toInt()}%)...")
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    needsInstallPermission -> {
                        Text(
                            "Download complete! Enable \"Install unknown apps\" once for SpooferPro " +
                                "so updates can launch automatically.",
                        )
                    }
                    downloadedApk != null -> {
                        Text("Download complete. Tap Install Update to finish updating.")
                    }
                    else -> {
                        Text("A new release (${update.versionTag}) is ready on GitHub Releases.")
                    }
                }
                if (update.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = update.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        confirmButton = {
            when {
                needsInstallPermission -> {
                    TextButton(onClick = {
                        runCatching { context.startActivity(appUpdateManager.buildInstallPermissionIntent()) }
                    }) {
                        Text("Allow Installs")
                    }
                }
                downloadedApk != null -> {
                    TextButton(onClick = {
                        appUpdateManager.launchApkInstaller(downloadedApk!!)
                        dismissedThisLaunch = true
                    }) {
                        Text("Install Update")
                    }
                }
                !isDownloading -> {
                    TextButton(onClick = {
                        val uri = android.net.Uri.parse(update.releasePageUrl)
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        dismissedThisLaunch = true
                    }) {
                        Text("Open Release")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { dismissedThisLaunch = true }) {
                Text("Later")
            }
        },
    )
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun RequestPermissions() {
    val permissionsState =
        rememberMultiplePermissionsState(
            permissions =
                listOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ),
        )

    LaunchedEffect(Unit) {
        permissionsState.launchMultiplePermissionRequest()
    }
}
