package com.synervoz.vocalfxchainsapp.audio

import android.content.Context
import com.synervoz.switchboard.sdk.Switchboard
import com.synervoz.vocalfxchainsapp.Config
import java.io.File

/**
 * Recording screen engine (SwitchboardSDK v3 JSON graph).
 *
 * The microphone is split: one branch is recorded dry ([Recorder]), the other is monitored through
 * the FX section (Harmonizer / Radio, toggled dry via [FxChains]) and a [Mute] (live monitoring),
 * mixed with a looping beat. The recorded take is the dry vocal, so FX choices here only affect
 * monitoring.
 *
 * ```
 * inputNode -> inputSplitter -> recorder (dry take)
 *                          \--> [FX section] -> mute -> mixer -> outputNode
 * beatPlayer -----------------------------------------> mixer
 * ```
 */
class RecordingAudioSystem(private val context: Context) {

    private var engineId: String = ""

    fun start() {
        val result = Switchboard.createEngine(graphJson())
        if (result.isError) throw RuntimeException("Failed to create audio engine: ${result.error}")
        engineId = result.value!!

        FxChains.applyPresets(P)
        FxChains.applyRouting(P)
        Switchboard.setValue(MUTE, "isMuted", true)
        Switchboard.callAction(BEAT, "load", mapOf("audioFilePath" to copyAssetToCache(Config.beatAssetName)))
        Switchboard.callAction(engineId, "start")
    }

    fun stop() {
        if (engineId.isEmpty()) return
        Switchboard.callAction(engineId, "stop")
        Switchboard.destroyEngine(engineId)
        engineId = ""
    }

    fun startRecording() = Switchboard.callAction(RECORDER, "start")

    /** Stops recording; the Recorder saves the dry take to its default `@output/recording.wav`. */
    fun stopRecording() {
        Switchboard.callAction(RECORDER, "stop")
    }

    val isRecording: Boolean
        get() = readBoolean(RECORDER, "isRecording")

    fun startBeat() = Switchboard.callAction(BEAT, "play")

    fun stopBeat() = Switchboard.callAction(BEAT, "stop")

    val isBeatPlaying: Boolean
        get() = readBoolean(BEAT, "isPlaying")

    fun enableLiveMonitoring(enable: Boolean) = Switchboard.setValue(MUTE, "isMuted", !enable)

    fun setApplyFXChain(enable: Boolean) {
        Config.applyFXChain = enable
        FxChains.applyRouting(P)
    }

    fun selectFXChain(index: Int) {
        Config.selectedFXChainIndex = index
        FxChains.applyRouting(P)
    }

    private fun readBoolean(id: String, key: String): Boolean {
        val result = Switchboard.getValue(id, key)
        return if (result.isError) false else (result.value as? Boolean ?: false)
    }

    private fun copyAssetToCache(assetName: String): String {
        val outFile = File(context.cacheDir, assetName)
        if (!outFile.exists()) {
            context.assets.open(assetName).use { input -> outFile.outputStream().use { input.copyTo(it) } }
        }
        return outFile.absolutePath
    }

    private fun graphJson(): String {
        val nodes = listOf(
            """{ "id": "$INPUT_SPLITTER", "type": "BusSplitter" }""",
            """{ "id": "$RECORDER", "type": "Recorder" }""",
            """{ "id": "$MUTE", "type": "Mute" }""",
            """{ "id": "$BEAT", "type": "AudioPlayer", "config": { "isLoopingEnabled": true } }""",
            """{ "id": "$MIXER", "type": "Mixer" }""",
        ) + FxChains.blockNodes(P)

        val connections = listOf(
            conn("inputNode", INPUT_SPLITTER),
            conn(INPUT_SPLITTER, RECORDER),
        ) + FxChains.blockConnections(P, sourceId = INPUT_SPLITTER, sinkId = MUTE) + listOf(
            conn(MUTE, MIXER),
            conn(BEAT, MIXER),
            conn(MIXER, "outputNode"),
        )

        return """
            {
              "type": "Realtime",
              "config": {
                "microphoneEnabled": true,
                "graph": {
                  "nodes": [ ${nodes.joinToString(",\n")} ],
                  "connections": [ ${connections.joinToString(",\n")} ]
                }
              }
            }
        """.trimIndent()
    }

    private fun conn(source: String, destination: String) =
        """{ "sourceNode": "$source", "destinationNode": "$destination" }"""

    companion object {
        private const val P = "rec_"
        private const val INPUT_SPLITTER = "${P}inputSplitter"
        private const val RECORDER = "${P}recorder"
        private const val MUTE = "${P}mute"
        private const val BEAT = "${P}beatPlayer"
        private const val MIXER = "${P}mixer"
    }
}
