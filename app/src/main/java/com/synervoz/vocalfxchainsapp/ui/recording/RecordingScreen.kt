package com.synervoz.vocalfxchainsapp.ui.recording

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synervoz.vocalfxchainsapp.Config
import com.synervoz.vocalfxchainsapp.audio.RecordingAudioSystem
import com.synervoz.vocalfxchainsapp.ui.SegmentedControl
import com.synervoz.vocalfxchainsapp.ui.SwitchboardLogo

private const val INSTRUCTIONS =
    "To start recording press Start Recording button.\n\n" +
        "To listen to the beat without recording press Listen to Beat button.\n\n" +
        "To enable live monitoring plug in headphones.\n\n" +
        "Use the Enable FX Chain switch to enable or disable FX during live monitoring.\n\n" +
        "Switch between the different FX Chains with the segmented control.\n\n" +
        "After starting recording press Stop Recording to finish and jump to the FX Editing screen."

/**
 * Recording screen — record a dry vocal over a looping beat, optionally monitoring through the FX
 * chain. Finishing navigates to the FX Editing screen. Owns a [RecordingAudioSystem].
 */
@Composable
fun RecordingScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { RecordingAudioSystem(context.applicationContext) }

    var isRecording by remember { mutableStateOf(false) }
    var isBeatPreviewing by remember { mutableStateOf(false) }
    var applyFX by remember { mutableStateOf(Config.applyFXChain) }
    var selectedChain by remember { mutableStateOf(Config.selectedFXChainIndex) }

    DisposableEffect(Unit) {
        engine.start()
        onDispose { engine.stop() }
    }
    LaunchedEffect(Unit) {
        engine.enableLiveMonitoring(isHeadsetConnected(context))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        SwitchboardLogo()
        Text(
            text = INSTRUCTIONS,
            fontSize = 17.sp,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
        )

        Button(
            onClick = {
                if (isRecording) {
                    engine.stopRecording()
                    engine.stopBeat()
                    isRecording = false
                    onFinish()
                } else {
                    engine.startRecording()
                    engine.startBeat()
                    isRecording = true
                }
            },
            enabled = !isBeatPreviewing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isRecording) "Stop Recording" else "Start Recording")
        }

        Button(
            onClick = {
                if (isBeatPreviewing) {
                    engine.stopBeat()
                    isBeatPreviewing = false
                } else {
                    engine.startBeat()
                    isBeatPreviewing = true
                }
            },
            enabled = !isRecording,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isBeatPreviewing) "Stop Beat" else "Listen to Beat")
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Text(text = "Enable FX Chain", fontSize = 17.sp, modifier = Modifier.weight(1f))
            Switch(checked = applyFX, onCheckedChange = { applyFX = it; engine.setApplyFXChain(it) })
        }

        Text(text = "Selected FX Chain", fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        SegmentedControl(
            options = listOf("Harmonizer", "Radio"),
            selectedIndex = selectedChain,
            onSelect = { selectedChain = it; engine.selectFXChain(it) },
        )
        Spacer(Modifier.height(8.dp))
    }
}

private fun isHeadsetConnected(context: Context): Boolean {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
    }
}
