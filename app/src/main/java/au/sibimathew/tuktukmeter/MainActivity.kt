package au.sibimathew.tuktukmeter

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import au.sibimathew.tuktukmeter.ui.MeterScreen
import au.sibimathew.tuktukmeter.ui.SettingsScreen
import au.sibimathew.tuktukmeter.ui.theme.TukTukMeterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = MeterSettingsStore(this)
        setContent {
            TukTukMeterTheme {
                TukTukMeterApp(store)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TukTukMeterApp(store: MeterSettingsStore) {
    val context = LocalContext.current
    val state by MeterRepository.state.collectAsState()
    var settings by remember { mutableStateOf(store.load()) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val meterActive = state is MeterState.AcquiringGps || state is MeterState.Running

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            MeterService.start(context, settings)
        } else {
            Toast.makeText(context, R.string.location_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    val startMeter = {
        val hasLocation = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val needsNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (hasLocation && !needsNotification) {
            MeterService.start(context, settings)
        } else {
            val permissions = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    BackHandler(enabled = showSettings) { showSettings = false }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (showSettings) R.string.settings else R.string.app_name))
                },
                actions = {
                    if (showSettings) {
                        TextButton(onClick = { showSettings = false }) { Text(stringResource(R.string.done)) }
                    } else if (!meterActive) {
                        TextButton(onClick = { showSettings = true }) { Text(stringResource(R.string.settings)) }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (showSettings && !meterActive) {
            SettingsScreen(
                settings = settings,
                onChange = {
                    settings = it
                    store.save(it)
                },
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            MeterScreen(
                state = state,
                settings = settings,
                onStart = startMeter,
                onStop = { MeterService.stop(context) },
                onNewTrip = { MeterRepository.reset() },
                onAddToll = { MeterRepository.addToll(it) },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
