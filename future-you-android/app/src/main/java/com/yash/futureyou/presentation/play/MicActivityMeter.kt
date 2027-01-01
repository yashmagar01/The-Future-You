package com.yash.futureyou.presentation.play

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.yash.futureyou.data.play.PlayScoring
import kotlin.math.max

/**
 * Lightweight, local-only microphone activity meter. It never stores or uploads audio; it only
 * samples PCM RMS so a practice stage can distinguish real speaking from a silent timer.
 */
internal class MicActivityMeter {
    private var audioRecord: AudioRecord? = null
    private var worker: Thread? = null
    @Volatile
    private var running = false

    @Volatile
    var isVoiceActive: Boolean = false
        private set

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        stop()
        return runCatching {
            val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
            if (minBuffer <= 0) return false
            val record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL,
                ENCODING,
                max(minBuffer, 4096)
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return false
            }
            record.startRecording()
            audioRecord = record
            running = true
            isVoiceActive = false
            worker = Thread {
                val buffer = ShortArray(2048)
                try {
                    while (running) {
                        val read = record.read(buffer, 0, buffer.size)
                        if (read > 0) {
                            val rms = PlayScoring.computeRmsPcm16(buffer, read)
                            isVoiceActive = PlayScoring.isVoiceActivity(rms)
                        } else if (read < 0) {
                            isVoiceActive = false
                        }
                    }
                } finally {
                    isVoiceActive = false
                }
            }.apply {
                isDaemon = true
                start()
            }
            true
        }.getOrDefault(false)
    }

    fun stop() {
        running = false
        isVoiceActive = false
        val rec = audioRecord
        audioRecord = null
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        worker?.interrupt()
        worker = null
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}
