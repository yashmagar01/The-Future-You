package com.yash.futureyou.data.storage

import com.yash.futureyou.domain.model.AudioSignalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MediaValidatorAndAudioTest {

    @Test
    fun classifyAudioSignal_handlesNoAudioTrack() {
        assertEquals(
            AudioSignalStatus.NO_AUDIO_TRACK,
            MediaValidator.classifyAudioSignal(hasAudioTrack = false, rmsDbfs = null, peakDbfs = null)
        )
    }

    @Test
    fun classifyAudioSignal_flagsVivoNoiseFloorAsSilentOrNoiseFloor() {
        // Exact values measured on Vivo V2065 with CameraX CAMCORDER source
        assertEquals(
            AudioSignalStatus.SILENT_OR_NOISE_FLOOR,
            MediaValidator.classifyAudioSignal(hasAudioTrack = true, rmsDbfs = -80.3f, peakDbfs = -65.2f)
        )
    }

    @Test
    fun classifyAudioSignal_flagsQuietAndUsableAudio() {
        assertEquals(
            AudioSignalStatus.LOW_LEVEL,
            MediaValidator.classifyAudioSignal(hasAudioTrack = true, rmsDbfs = -46.0f, peakDbfs = -28.0f)
        )
        assertEquals(
            AudioSignalStatus.USABLE_AUDIO,
            MediaValidator.classifyAudioSignal(hasAudioTrack = true, rmsDbfs = -22.0f, peakDbfs = -5.0f)
        )
    }

    @Test
    fun computePcm16Stats_distinguishesNoiseFloorFromSpeechSine() {
        val noise = ShortArray(4800) { idx -> if (idx % 2 == 0) 3 else -3 }
        val noiseStats = MediaValidator.computePcm16Stats(noise)
        assertNotNull(noiseStats.rmsDbfs)
        assertNotNull(noiseStats.peakDbfs)
        assertEquals(
            AudioSignalStatus.SILENT_OR_NOISE_FLOOR,
            MediaValidator.classifyAudioSignal(true, noiseStats.rmsDbfs, noiseStats.peakDbfs)
        )

        val sine = ShortArray(4800) { i ->
            (8000.0 * sin(2.0 * PI * 220.0 * i / 48000.0)).toInt().toShort()
        }
        val sineStats = MediaValidator.computePcm16Stats(sine)
        assertTrue((sineStats.rmsDbfs ?: -99f) > -20f)
        assertEquals(
            AudioSignalStatus.USABLE_AUDIO,
            MediaValidator.classifyAudioSignal(true, sineStats.rmsDbfs, sineStats.peakDbfs)
        )
    }
}
