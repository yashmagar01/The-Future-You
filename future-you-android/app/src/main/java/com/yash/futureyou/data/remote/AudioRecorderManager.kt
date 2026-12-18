package com.yash.futureyou.data.remote

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface AudioRecorderController {
    fun startRecording(ownerId: String): String
    fun pauseRecording(ownerId: String)
    fun resumeRecording(ownerId: String)
    fun stopRecording(ownerId: String): String
    fun cancelRecording(ownerId: String)
    fun getMaxAmplitude(ownerId: String): Int = 0
}

/**
 * Manages real native MediaRecorder lifecycle for speech reflection capture.
 */
@Singleton
class AudioRecorderManager @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioRecorderController {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var activeOwnerId: String? = null

    @Synchronized
    override fun startRecording(ownerId: String): String {
        stopAndReleaseInternal()
        val dir = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }
        val file = File(dir, "rec_${UUID.randomUUID()}.m4a")
        currentFile = file
        activeOwnerId = ownerId

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            return file.absolutePath
        } catch (t: Throwable) {
            runCatching { mediaRecorder.reset() }
            runCatching { mediaRecorder.release() }
            runCatching {
                if (file.exists()) {
                    file.delete()
                }
            }
            currentFile = null
            activeOwnerId = null
            throw t
        }
    }

    @Synchronized
    override fun pauseRecording(ownerId: String) {
        if (activeOwnerId != ownerId) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { recorder?.pause() }
        }
    }

    @Synchronized
    override fun resumeRecording(ownerId: String) {
        if (activeOwnerId != ownerId) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { recorder?.resume() }
        }
    }

    @Synchronized
    override fun stopRecording(ownerId: String): String {
        if (activeOwnerId != ownerId) return ""
        val path = currentFile?.absolutePath ?: ""
        runCatching { recorder?.stop() }
        stopAndReleaseInternal()
        activeOwnerId = null
        return path
    }

    @Synchronized
    override fun cancelRecording(ownerId: String) {
        if (activeOwnerId != ownerId) return
        stopAndReleaseInternal()
        currentFile?.let { file ->
            if (file.exists()) {
                file.delete()
            }
        }
        currentFile = null
        activeOwnerId = null
    }

    @Synchronized
    override fun getMaxAmplitude(ownerId: String): Int {
        if (activeOwnerId != ownerId) return 0
        return runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
    }

    private fun stopAndReleaseInternal() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }
}
