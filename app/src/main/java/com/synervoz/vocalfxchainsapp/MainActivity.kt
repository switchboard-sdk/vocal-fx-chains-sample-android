package com.synervoz.vocalfxchainsapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.synervoz.switchboard.sdk.Switchboard
import com.synervoz.switchboardsuperpowered.SuperpoweredExtension
import com.synervoz.vocalfxchainsapp.ui.fxediting.FXEditingScreen
import com.synervoz.vocalfxchainsapp.ui.recording.RecordingScreen
import com.synervoz.vocalfxchainsapp.ui.theme.VocalFXChainsAppTheme

private enum class Screen { RECORDING, FX_EDITING }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Load Superpowered before initialize() so its license (from the extensions config) is
        // applied and its nodes can be instantiated.
        SuperpoweredExtension.load()
        Switchboard.initialize(
            this,
            Config.clientID,
            Config.clientSecret,
            mapOf("Superpowered" to mapOf("superpoweredLicenseKey" to Config.superpoweredLicenseKey)),
        )

        setContent {
            VocalFXChainsAppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MicrophonePermissionGate {
                        AppNavigation()
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    var screen by remember { mutableStateOf(Screen.RECORDING) }
    when (screen) {
        Screen.RECORDING -> RecordingScreen(onFinish = { screen = Screen.FX_EDITING })
        // A fresh screen instance is created per navigation so its audio engine is torn down
        // (via DisposableEffect) when navigating away.
        Screen.FX_EDITING -> FXEditingScreen(onBack = { screen = Screen.RECORDING })
    }
}

@Composable
private fun MicrophonePermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        granted = isGranted
    }
    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(Manifest.permission.RECORD_AUDIO)
    }

    if (granted) {
        content()
    } else {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Microphone permission is required to record vocals.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) }) {
                Text("Grant permission")
            }
        }
    }
}
