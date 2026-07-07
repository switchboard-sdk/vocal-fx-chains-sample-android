package com.synervoz.vocalfxchainsapp

import com.synervoz.switchboard.sdk.Switchboard
import java.io.File

/**
 * App-wide credentials and the mutable FX-chain selection state shared between the Recording and
 * FX Editing screens.
 */
object Config {
    const val clientID = "Synervoz"
    const val clientSecret = "VocalFXChainsApp"
    const val superpoweredLicenseKey = "ExampleLicenseKey-WillExpire-OnNextUpdate"

    const val beatAssetName = "trap130bpm.mp3"

    // FX Chain indices.
    const val HARMONIZER = 0
    const val RADIO = 1

    // Preset indices.
    const val LOW = 0
    const val HIGH = 1

    var applyFXChain = false
    var selectedFXChainIndex = HARMONIZER
    var harmonizerPreset = LOW
    var radioPreset = LOW

    /**
     * The Recorder saves the dry vocal to its default `@output/recording.wav`, which resolves under
     * the SDK temporary directory. Both screens use this path (Recording writes it, FX Editing reads it).
     */
    fun cleanVocalRecordingFilePath(): String =
        File(File(tempDir(), "output"), "recording.wav").absolutePath

    /** The offline renderer writes the final mix here. */
    fun finalMixRecordingFilePath(): String =
        File(tempDir(), "final_mix.wav").absolutePath

    private fun tempDir(): String {
        val result = Switchboard.getValue("switchboard", "tempDirPath")
        return if (result.isError) "" else (result.value as? String ?: "")
    }
}
