package com.synervoz.vocalfxchainsapp.audio

import com.synervoz.switchboard.sdk.Switchboard
import com.synervoz.vocalfxchainsapp.Config

/**
 * Shared builder for the vocal FX section, reused by both the Recording and FX Editing graphs (and
 * the offline renderer). Both FX chains — Harmonizer and Radio — live in the graph as
 * `SubgraphProcessor` nodes; a `BusSelect` picks the active chain and another `BusSelect` toggles
 * the whole FX section against the dry signal, so switching chains / toggling FX needs no engine
 * rebuild. Node ids are namespaced by [prefix] so multiple engines can coexist.
 *
 * Wiring (given a `source` and a `sink`):
 * ```
 * source -> harmFX  -> chainSelect[0]
 * source -> radioFX -> chainSelect[1]
 * chainSelect -> fxSelect[0]
 * source ------> fxSelect[1]   (dry)
 * fxSelect -> sink
 * ```
 */
object FxChains {

    fun chainSelectId(prefix: String) = "${prefix}chainSelect"
    fun fxSelectId(prefix: String) = "${prefix}fxSelect"
    private fun harmFxId(prefix: String) = "${prefix}harmFX"
    private fun radioFxId(prefix: String) = "${prefix}radioFX"

    /** The four outer FX-section nodes (both subgraphs + the two selectors). */
    fun blockNodes(prefix: String): List<String> = listOf(
        harmonizerNode(prefix),
        radioNode(prefix),
        """{ "id": "${chainSelectId(prefix)}", "type": "BusSelect", "config": { "numberOfInputs": 2 } }""",
        """{ "id": "${fxSelectId(prefix)}", "type": "BusSelect", "config": { "numberOfInputs": 2 } }""",
    )

    /** Connections wiring the FX section between [sourceId] and [sinkId]. Order sets the bus index. */
    fun blockConnections(prefix: String, sourceId: String, sinkId: String): List<String> = listOf(
        conn(sourceId, harmFxId(prefix)),
        conn(sourceId, radioFxId(prefix)),
        conn(harmFxId(prefix), chainSelectId(prefix)), // chainSelect bus 0 = harmonizer
        conn(radioFxId(prefix), chainSelectId(prefix)), // chainSelect bus 1 = radio
        conn(chainSelectId(prefix), fxSelectId(prefix)), // fxSelect bus 0 = processed
        conn(sourceId, fxSelectId(prefix)), // fxSelect bus 1 = dry
        conn(fxSelectId(prefix), sinkId),
    )

    /** Applies the current FX on/off + selected-chain routing (BusSelect values are runtime-only). */
    fun applyRouting(prefix: String) {
        Switchboard.setValue(chainSelectId(prefix), "selectedBus", Config.selectedFXChainIndex)
        Switchboard.setValue(fxSelectId(prefix), "selectedBus", if (Config.applyFXChain) 0 else 1)
    }

    /** Applies both chains' current presets (Gain values are runtime-only, so must be set here too). */
    fun applyPresets(prefix: String) {
        applyHarmonizerPreset(prefix, Config.harmonizerPreset)
        applyRadioPreset(prefix, Config.radioPreset)
    }

    fun applyHarmonizerPreset(prefix: String, preset: Int) {
        val high = preset == Config.HIGH
        set("${prefix}h_avpc", "enabled", true)
        set("${prefix}h_avpc", "range", 0) // WIDE
        set("${prefix}h_avpc", "scale", 1) // CMAJOR
        set("${prefix}h_avpc", "speed", if (high) 2 else 1) // EXTREME / MEDIUM
        set("${prefix}h_lowPitch", "enabled", true)
        set("${prefix}h_lowPitch", "pitchShiftCents", -400)
        set("${prefix}h_lowGain", "gain", if (high) 1.0f else 0.4f)
        set("${prefix}h_highPitch", "enabled", true)
        set("${prefix}h_highPitch", "pitchShiftCents", 400)
        set("${prefix}h_highGain", "gain", if (high) 1.0f else 0.4f)
        set("${prefix}h_reverb", "enabled", true)
        set("${prefix}h_reverb", "mix", if (high) 0.015f else 0.008f)
        set("${prefix}h_reverb", "width", 0.7f)
        set("${prefix}h_reverb", "damp", 0.5f)
        set("${prefix}h_reverb", "roomSize", if (high) 0.75f else 0.5f)
        set("${prefix}h_reverb", "predelayMs", 10.0f)
    }

    fun applyRadioPreset(prefix: String, preset: Int) {
        val high = preset == Config.HIGH
        set("${prefix}r_filter", "enabled", true)
        set("${prefix}r_filter", "type", 2) // Bandlimited_Bandpass
        set("${prefix}r_filter", "frequency", 3648.0f)
        set("${prefix}r_filter", "octave", if (high) 0.3f else 0.7f)
        set("${prefix}r_dist", "enabled", true)
        set("${prefix}r_reverb", "enabled", true)
        set("${prefix}r_reverb", "mix", if (high) 0.015f else 0.008f)
        set("${prefix}r_reverb", "width", 0.7f)
        set("${prefix}r_reverb", "damp", 0.5f)
        set("${prefix}r_reverb", "roomSize", if (high) 0.75f else 0.5f)
        set("${prefix}r_reverb", "predelayMs", 10.0f)
    }

    private fun set(id: String, key: String, value: Any) = Switchboard.setValue(id, key, value)

    private fun conn(source: String, destination: String) =
        """{ "sourceNode": "$source", "destinationNode": "$destination" }"""

    private fun harmonizerNode(p: String): String = """
        {
          "id": "${harmFxId(p)}", "type": "SubgraphProcessor",
          "config": { "graph": {
            "nodes": [
              { "id": "${p}h_avpc", "type": "Superpowered.AutomaticVocalPitchCorrection", "config": { "enabled": true } },
              { "id": "${p}h_split", "type": "BusSplitter" },
              { "id": "${p}h_lowPitch", "type": "Superpowered.PitchShift", "config": { "enabled": true, "pitchShiftCents": -400 } },
              { "id": "${p}h_lowGain", "type": "Gain" },
              { "id": "${p}h_highPitch", "type": "Superpowered.PitchShift", "config": { "enabled": true, "pitchShiftCents": 400 } },
              { "id": "${p}h_highGain", "type": "Gain" },
              { "id": "${p}h_mixer", "type": "Mixer" },
              { "id": "${p}h_reverb", "type": "Superpowered.Reverb", "config": { "enabled": true } }
            ],
            "connections": [
              { "sourceNode": "inputNode", "destinationNode": "${p}h_avpc" },
              { "sourceNode": "${p}h_avpc", "destinationNode": "${p}h_split" },
              { "sourceNode": "${p}h_split", "destinationNode": "${p}h_lowPitch" },
              { "sourceNode": "${p}h_split", "destinationNode": "${p}h_highPitch" },
              { "sourceNode": "${p}h_split", "destinationNode": "${p}h_mixer" },
              { "sourceNode": "${p}h_lowPitch", "destinationNode": "${p}h_lowGain" },
              { "sourceNode": "${p}h_lowGain", "destinationNode": "${p}h_mixer" },
              { "sourceNode": "${p}h_highPitch", "destinationNode": "${p}h_highGain" },
              { "sourceNode": "${p}h_highGain", "destinationNode": "${p}h_mixer" },
              { "sourceNode": "${p}h_mixer", "destinationNode": "${p}h_reverb" },
              { "sourceNode": "${p}h_reverb", "destinationNode": "outputNode" }
            ]
          } }
        }
    """.trimIndent()

    private fun radioNode(p: String): String = """
        {
          "id": "${radioFxId(p)}", "type": "SubgraphProcessor",
          "config": { "graph": {
            "nodes": [
              { "id": "${p}r_filter", "type": "Superpowered.Filter", "config": { "enabled": true, "type": 2, "frequency": 3648.0, "octave": 0.7 } },
              { "id": "${p}r_dist", "type": "Superpowered.GuitarDistortion", "config": { "enabled": true } },
              { "id": "${p}r_reverb", "type": "Superpowered.Reverb", "config": { "enabled": true } }
            ],
            "connections": [
              { "sourceNode": "inputNode", "destinationNode": "${p}r_filter" },
              { "sourceNode": "${p}r_filter", "destinationNode": "${p}r_dist" },
              { "sourceNode": "${p}r_dist", "destinationNode": "${p}r_reverb" },
              { "sourceNode": "${p}r_reverb", "destinationNode": "outputNode" }
            ]
          } }
        }
    """.trimIndent()
}
