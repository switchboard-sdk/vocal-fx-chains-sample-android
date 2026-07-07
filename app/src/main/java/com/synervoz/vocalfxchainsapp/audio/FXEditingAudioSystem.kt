package com.synervoz.vocalfxchainsapp.audio

import android.content.Context
import com.synervoz.switchboard.sdk.Switchboard
import com.synervoz.vocalfxchainsapp.Config
import java.io.File

/**
 * FX Editing screen engine (SwitchboardSDK v3 JSON graph).
 *
 * Plays the looping beat and the recorded vocal, runs the vocal through the FX section
 * ([FxChains]) with per-track volume, and mixes to the output. Export renders the same graph
 * offline (a separate `Offline` engine) to a file.
 *
 * ```
 * beatPlayer  -> beatGain  --------------------------> mixer -> outputNode
 * vocalPlayer -> vocalGain -> vocalSplitter -> [FX] -> mixer
 * ```
 */
class FXEditingAudioSystem(private val context: Context) {

    private var engineId: String = ""

    private var vocalVolume: Float = 1.0f
    private var beatVolume: Float = 1.0f

    fun start() {
        val result = Switchboard.createEngine(realtimeGraphJson())
        if (result.isError) throw RuntimeException("Failed to create audio engine: ${result.error}")
        engineId = result.value!!

        applyState(P)
        Switchboard.callAction("${P}beatPlayer", "load", mapOf("audioFilePath" to copyAssetToCache(Config.beatAssetName)))
        Switchboard.callAction("${P}vocalPlayer", "load", mapOf("audioFilePath" to Config.cleanVocalRecordingFilePath()))
        Switchboard.callAction(engineId, "start")
    }

    fun stop() {
        if (engineId.isEmpty()) return
        Switchboard.callAction(engineId, "stop")
        Switchboard.destroyEngine(engineId)
        engineId = ""
    }

    fun togglePlayback() {
        if (isPlaying) stopPlayback() else startPlayback()
    }

    fun startPlayback() {
        Switchboard.callAction("${P}beatPlayer", "play")
        Switchboard.callAction("${P}vocalPlayer", "play")
    }

    fun stopPlayback() {
        Switchboard.callAction("${P}beatPlayer", "stop")
        Switchboard.callAction("${P}vocalPlayer", "stop")
    }

    val isPlaying: Boolean
        get() {
            val result = Switchboard.getValue("${P}beatPlayer", "isPlaying")
            return if (result.isError) false else (result.value as? Boolean ?: false)
        }

    fun setVocalVolume(volume: Float) {
        vocalVolume = volume
        Switchboard.setValue("${P}vocalGain", "gain", volume)
    }

    fun setBeatVolume(volume: Float) {
        beatVolume = volume
        Switchboard.setValue("${P}beatGain", "gain", volume)
    }

    fun setApplyFXChain(enable: Boolean) {
        Config.applyFXChain = enable
        FxChains.applyRouting(P)
    }

    fun selectFXChain(index: Int) {
        Config.selectedFXChainIndex = index
        FxChains.applyRouting(P)
    }

    fun selectFXChainPreset(preset: Int) {
        if (Config.selectedFXChainIndex == Config.HARMONIZER) {
            Config.harmonizerPreset = preset
            FxChains.applyHarmonizerPreset(P, preset)
        } else {
            Config.radioPreset = preset
            FxChains.applyRadioPreset(P, preset)
        }
    }

    /** Renders the current mix offline to [Config.finalMixRecordingFilePath]. Runs synchronously. */
    fun renderMix(): String {
        val durationResult = Switchboard.getValue("${P}vocalPlayer", "duration")
        val duration = if (durationResult.isError) 0.0 else (durationResult.value as? Number)?.toDouble() ?: 0.0
        val outputPath = Config.finalMixRecordingFilePath()

        val result = Switchboard.createEngine(offlineGraphJson(duration, outputPath))
        if (result.isError) throw RuntimeException("Failed to create offline renderer: ${result.error}")
        val offlineId = result.value!!

        applyState(OFFLINE_P)
        Switchboard.callAction("${OFFLINE_P}beatPlayer", "load", mapOf("audioFilePath" to copyAssetToCache(Config.beatAssetName)))
        Switchboard.callAction("${OFFLINE_P}vocalPlayer", "load", mapOf("audioFilePath" to Config.cleanVocalRecordingFilePath()))
        Switchboard.callAction("${OFFLINE_P}beatPlayer", "play")
        Switchboard.callAction("${OFFLINE_P}vocalPlayer", "play")

        Switchboard.callAction(offlineId, "process")
        Switchboard.destroyEngine(offlineId)
        return outputPath
    }

    /** Applies the current presets, routing and volumes to the engine identified by [prefix]. */
    private fun applyState(prefix: String) {
        FxChains.applyPresets(prefix)
        FxChains.applyRouting(prefix)
        Switchboard.setValue("${prefix}vocalGain", "gain", vocalVolume)
        Switchboard.setValue("${prefix}beatGain", "gain", beatVolume)
    }

    private fun copyAssetToCache(assetName: String): String {
        val outFile = File(context.cacheDir, assetName)
        if (!outFile.exists()) {
            context.assets.open(assetName).use { input -> outFile.outputStream().use { input.copyTo(it) } }
        }
        return outFile.absolutePath
    }

    private fun graphBody(p: String): String {
        val nodes = listOf(
            """{ "id": "${p}beatPlayer", "type": "AudioPlayer", "config": { "isLoopingEnabled": true } }""",
            """{ "id": "${p}beatGain", "type": "Gain" }""",
            """{ "id": "${p}vocalPlayer", "type": "AudioPlayer", "config": { "isLoopingEnabled": true } }""",
            """{ "id": "${p}vocalGain", "type": "Gain" }""",
            """{ "id": "${p}vocalSplitter", "type": "BusSplitter" }""",
            """{ "id": "${p}mixer", "type": "Mixer" }""",
        ) + FxChains.blockNodes(p)

        val connections = listOf(
            conn("${p}beatPlayer", "${p}beatGain"),
            conn("${p}beatGain", "${p}mixer"),
            conn("${p}vocalPlayer", "${p}vocalGain"),
            conn("${p}vocalGain", "${p}vocalSplitter"),
        ) + FxChains.blockConnections(p, sourceId = "${p}vocalSplitter", sinkId = "${p}mixer") + listOf(
            conn("${p}mixer", "outputNode"),
        )

        return """"nodes": [ ${nodes.joinToString(",\n")} ], "connections": [ ${connections.joinToString(",\n")} ]"""
    }

    private fun realtimeGraphJson(): String = """
        {
          "type": "Realtime",
          "config": { "graph": { ${graphBody(P)} } }
        }
    """.trimIndent()

    private fun offlineGraphJson(duration: Double, outputPath: String): String = """
        {
          "type": "Offline",
          "config": {
            "sampleRate": 48000,
            "maxNumberOfSecondsToRender": $duration,
            "outputFiles": [ { "filePath": "$outputPath", "numberOfChannels": 2 } ],
            "graph": { ${graphBody(OFFLINE_P)} }
          }
        }
    """.trimIndent()

    private fun conn(source: String, destination: String) =
        """{ "sourceNode": "$source", "destinationNode": "$destination" }"""

    companion object {
        private const val P = "fx_"
        private const val OFFLINE_P = "off_"
    }
}
