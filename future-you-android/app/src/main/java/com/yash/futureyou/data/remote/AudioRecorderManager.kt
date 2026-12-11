package com.yash.futureyou.data.remote

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages real native MediaRecorder lifecycle for speech reflection capture.
 */
@Singleton
class AudioRecorderManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(): String {
        stopAndReleaseInternal()
        val dir = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }
        val file = File(dir, "rec_${UUID.randomUUID()}.m4a")
        currentFile = file

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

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
    }

    fun pauseRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { recorder?.pause() }
        }
    }

    fun resumeRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { recorder?.resume() }
        }
    }

    fun stopRecording(): String {
        val path = currentFile?.absolutePath ?: ""
        runCatching { recorder?.stop() }
        stopAndReleaseInternal()
        return path
    }

    fun cancelRecording() {
        stopAndReleaseInternal()
        currentFile?.let { file ->
            if (file.exists()) {
                file.delete()
            }
        }
        currentFile = null
    }

    private fun stopAndReleaseInternal() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }
}
