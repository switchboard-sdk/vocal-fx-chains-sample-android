package com.synervoz.vocalfxchainsapp.ui.fxediting

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synervoz.switchboard.sdk.utils.FileExporter
import com.synervoz.vocalfxchainsapp.Config
import com.synervoz.vocalfxchainsapp.audio.FXEditingAudioSystem
import com.synervoz.vocalfxchainsapp.ui.SegmentedControl
import com.synervoz.vocalfxchainsapp.ui.SwitchboardLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val INSTRUCTIONS =
    "Enable or disable the FX Chain on the vocals.\n\n" +
        "Select the current applied FX Chain.\n\n" +
        "Change the current preset for the FX Chain.\n\n" +
        "Change the individual volumes of the beat and vocals.\n\n" +
        "Listen to the mix by tapping Start Playback.\n\n" +
        "Export your mix with the Export button."

/**
 * FX Editing screen — play back the recorded vocal + beat through the FX chain, tweak the chain /
 * preset / volumes, and export the rendered mix. Owns an [FXEditingAudioSystem].
 */
@Composable
fun FXEditingScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { FXEditingAudioSystem(context.applicationContext) }

    var isPlaying by remember { mutableStateOf(false) }
    var applyFX by remember { mutableStateOf(Config.applyFXChain) }
    var selectedChain by remember { mutableStateOf(Config.selectedFXChainIndex) }
    var selectedPreset by remember {
        mutableStateOf(if (Config.selectedFXChainIndex == Config.HARMONIZER) Config.harmonizerPreset else Config.radioPreset)
    }
    var vocalVolume by remember { mutableStateOf(1f) }
    var beatVolume by remember { mutableStateOf(1f) }
    var exporting by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        engine.start()
        onDispose { engine.stop() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    .padding(vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Enable FX Chain", fontSize = 17.sp, modifier = Modifier.weight(1f))
                Switch(checked = applyFX, onCheckedChange = { applyFX = it; engine.setApplyFXChain(it) })
            }

            SegmentedControl(
                options = listOf("Harmonizer", "Radio"),
                selectedIndex = selectedChain,
                onSelect = {
                    selectedChain = it
                    engine.selectFXChain(it)
                    selectedPreset = if (it == Config.HARMONIZER) Config.harmonizerPreset else Config.radioPreset
                    engine.selectFXChainPreset(selectedPreset)
                },
                modifier = Modifier.padding(vertical = 4.dp),
            )

            Text(text = "FX Chain Preset", fontSize = 15.sp)
            SegmentedControl(
                options = listOf("Low", "High"),
                selectedIndex = selectedPreset,
                onSelect = { selectedPreset = it; engine.selectFXChainPreset(it) },
                modifier = Modifier.padding(vertical = 4.dp),
            )

            Text(text = "Vocal Volume", fontSize = 15.sp)
            Slider(
                value = vocalVolume,
                onValueChange = { vocalVolume = it; engine.setVocalVolume(it) },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(text = "Beat Volume", fontSize = 15.sp)
            Slider(
                value = beatVolume,
                onValueChange = { beatVolume = it; engine.setBeatVolume(it) },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { engine.togglePlayback(); isPlaying = !isPlaying },
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (isPlaying) "Stop Playback" else "Start Playback")
            }

            Button(
                onClick = {
                    scope.launch {
                        if (isPlaying) {
                            engine.stopPlayback()
                            isPlaying = false
                        }
                        exporting = true
                        val path = withContext(Dispatchers.IO) { engine.renderMix() }
                        exporting = false
                        (context as? Activity)?.let { FileExporter.export(it, path) }
                    }
                },
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Export")
            }
        }

        if (exporting) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center).size(50.dp))
        }
    }
}
