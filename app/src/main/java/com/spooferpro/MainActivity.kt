package com.spooferpro

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.spooferpro.data.LocationLinkParser
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.TransitSessionHolder
import com.spooferpro.navigation.NavGraph
import com.spooferpro.service.MockLocationService
import com.spooferpro.ui.theme.SpooferTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var prefsDataStore: PreferencesDataStore

    @Inject
    lateinit var transitSessionHolder: TransitSessionHolder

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
