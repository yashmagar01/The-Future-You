package com.yash.futureyou.presentation.play

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.VoiceMeterState
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Real PCM-16 AudioRecord recorder that measures honest RMS voice activity and writes a
 * playable WAV file in app-private storage (filesDir/play_takes).
 */
class PcmVoiceRecorder(private val context: Context) {
    private val isRunning = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var outputFile: File? = null

    @Volatile
    var detectedVoiceSeconds: Double = 0.0
        private set

    @Volatile
    var totalCapturedSeconds: Double = 0.0
        private set

    @Volatile
    var currentRms: Double = 0.0
        private set

    @Volatile
    var meterState: VoiceMeterState = VoiceMeterState.IDLE
        private set

    @SuppressLint("MissingPermission")
    fun start(
        onProgress: (elapsedSec: Double, voiceSec: Double, isSpeaking: Boolean, rms: Double) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        stop()
        detectedVoiceSeconds = 0.0
        totalCapturedSeconds = 0.0
        currentRms = 0.0

        val sampleRate = 16_000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) {
            meterState = VoiceMeterState.UNAVAILABLE
            onError("Microphone hardware is unavailable on this device.")
            return false
        }
        val bufferSize = maxOf(minBuf * 2, sampleRate / 5 * 2)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                encoding,
                bufferSize
            )
        } catch (e: SecurityException) {
            meterState = VoiceMeterState.UNAVAILABLE
            onError("Microphone permission denied.")
            return false
        } catch (e: Exception) {
            meterState = VoiceMeterState.UNAVAILABLE
            onError(e.message ?: "Unable to open microphone.")
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            meterState = VoiceMeterState.UNAVAILABLE
            onError("Unable to initialize microphone.")
            return false
        }

        val dir = File(context.filesDir, "play_takes").apply { if (!exists()) mkdirs() }
        val wavFile = File(dir, "play_voice_${UUID.randomUUID()}.wav")
        outputFile = wavFile
        audioRecord = record
        isRunning.set(true)
        meterState = VoiceMeterState.ACTIVE

        try {
            record.startRecording()
        } catch (e: Exception) {
            isRunning.set(false)
            runCatching { record.release() }
            audioRecord = null
            meterState = VoiceMeterState.UNAVAILABLE
            onError(e.message ?: "Unable to start recording.")
            return false
        }

        workerThread = thread(name = "PlayPcmRecorder") {
            val shortBuf = ShortArray(sampleRate / 10) // 100ms chunks
            val byteBuf = ByteArray(shortBuf.size * 2)
            var totalBytesWritten = 0L
            val startedNs = System.nanoTime()
            var lastTickNs = startedNs
            var fos: FileOutputStream? = null
            try {
                fos = FileOutputStream(wavFile)
                // Reserve 44-byte RIFF/WAVE header, filled when stopped.
                fos.write(ByteArray(44))
                while (isRunning.get()) {
                    val readCount = record.read(shortBuf, 0, shortBuf.size)
                    if (readCount > 0) {
                        val rms = PlayScoring.computeRmsPcm16(shortBuf, readCount)
                        val speaking = PlayScoring.isVoiceActivity(rms)
                        val nowNs = System.nanoTime()
                        val dtSec = ((nowNs - lastTickNs) / 1_000_000_000.0).coerceIn(0.0, 0.5)
                        lastTickNs = nowNs
                        val elapsedSec = ((nowNs - startedNs) / 1_000_000_000.0).coerceAtLeast(0.0)
                        currentRms = rms
                        totalCapturedSeconds = elapsedSec
                        if (speaking) {
                            detectedVoiceSeconds += dtSec
                        }

                        var bi = 0
                        for (i in 0 until readCount) {
                            val s = shortBuf[i].toInt()
                            byteBuf[bi++] = (s and 0xFF).toByte()
                            byteBuf[bi++] = ((s ushr 8) and 0xFF).toByte()
                        }
                        fos.write(byteBuf, 0, bi)
                        totalBytesWritten += bi

                        onProgress(elapsedSec, detectedVoiceSeconds, speaking, rms)
                    } else if (readCount < 0) {
                        meterState = VoiceMeterState.UNAVAILABLE
                        break
                    }
                }
            } catch (_: Exception) {
                meterState = VoiceMeterState.UNAVAILABLE
            } finally {
                runCatching { fos?.flush() }
                runCatching { fos?.close() }
                if (totalBytesWritten > 0 && wavFile.exists()) {
                    runCatching { writeWavHeader(wavFile, totalBytesWritten, sampleRate, 1, 16) }
                }
            }
        }
        return true
    }

    fun stop(): String? {
        isRunning.set(false)
        runCatching { audioRecord?.stop() }
        runCatching { workerThread?.join(500L) }
        workerThread = null
        runCatching { audioRecord?.release() }
        audioRecord = null
        val path = outputFile?.takeIf { it.exists() && it.length() > 44L }?.absolutePath
        return path
    }

    fun releaseAndDelete() {
        stop()
        runCatching { outputFile?.delete() }
        outputFile = null
        meterState = VoiceMeterState.IDLE
    }

    private fun writeWavHeader(
        file: File,
        totalAudioLen: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val totalDataLen = totalAudioLen + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8L
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        putIntLE(header, 4, totalDataLen.toInt())
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        putIntLE(header, 16, 16)
        putShortLE(header, 20, 1) // PCM
        putShortLE(header, 22, channels.toShort())
        putIntLE(header, 24, sampleRate)
        putIntLE(header, 28, byteRate.toInt())
        putShortLE(header, 32, blockAlign)
        putShortLE(header, 34, bitsPerSample.toShort())
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        putIntLE(header, 40, totalAudioLen.toInt())

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    private fun putIntLE(arr: ByteArray, offset: Int, value: Int) {
        arr[offset] = (value and 0xFF).toByte()
        arr[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        arr[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        arr[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun putShortLE(arr: ByteArray, offset: Int, value: Short) {
        arr[offset] = (value.toInt() and 0xFF).toByte()
        arr[offset + 1] = ((value.toInt() ushr 8) and 0xFF).toByte()
    }
}

/**
 * Simple TTS wrapper for Play intro coaching and Listening Quiz spoken prompts.
 */
class PlayTtsSpeaker(context: Context) {
    private var ready = false
    private var tts: TextToSpeech? = null
    private var pendingText: String? = null
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(0.96f)
                tts?.setPitch(1.05f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged?.invoke(true)
                    }
                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                })
                ready = true
                pendingText?.let {
                    pendingText = null
                    speak(it)
                }
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!ready) {
            pendingText = text
            return
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "play_${System.currentTimeMillis()}")
    }

    fun stop() {
        pendingText = null
        runCatching { tts?.stop() }
        onSpeakingChanged?.invoke(false)
    }

    fun shutdown() {
        pendingText = null
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }
}

/**
 * Plays the bundled Saarthi ElevenLabs level clip (assets/audio/levels/level<N>.mp3).
 * Static assets only: no API keys, runtime API calls, or system TTS.
 */
class PlayLevelVoicePlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    fun play(levelNumber: Int, onFinished: (() -> Unit)? = null) {
        stop()
        val afd = runCatching {
            context.assets.openFd("audio/levels/level$levelNumber.mp3")
        }.getOrNull()
        if (afd == null) {
            onFinished?.invoke()
            return
        }
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            mp.setOnCompletionListener {
                releasePlayer()
                onSpeakingChanged?.invoke(false)
                onFinished?.invoke()
            }
            mp.setOnErrorListener { _, _, _ ->
                releasePlayer()
                onSpeakingChanged?.invoke(false)
                onFinished?.invoke()
                true
            }
            mp.prepare()
            mp.start()
            onSpeakingChanged?.invoke(true)
        } catch (_: Exception) {
            releasePlayer()
            onSpeakingChanged?.invoke(false)
            onFinished?.invoke()
        } finally {
            runCatching { afd.close() }
        }
    }

    fun stop() {
        val wasPlaying = player != null
        releasePlayer()
        if (wasPlaying) onSpeakingChanged?.invoke(false)
    }

    fun shutdown() {
        onSpeakingChanged = null
        stop()
    }

    private fun releasePlayer() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }
}

/**
 * Local MediaPlayer wrapper for reviewing recorded WAV audio takes.
 */
class PlayAudioTakePlayer {
    private var player: MediaPlayer? = null

    fun play(path: String, onComplete: () -> Unit, onError: (String) -> Unit) {
        stop()
        val file = File(path)
        if (!file.exists()) {
            onError("Recorded take not found.")
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { onComplete() }
                setOnErrorListener { _, _, _ ->
                    onError("Unable to play recording.")
                    true
                }
                prepare()
                start()
            }
            player = mp
        } catch (e: Exception) {
            onError(e.message ?: "Unable to play recording.")
        }
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }
}

/**
 * Controller passed into PlayCameraPreview when recording local video takes via CameraX.
 */
class PlayVideoRecorderController(private val context: Context) {
    var videoCapture: VideoCapture<Recorder>? = null
    private val stateLock = Any()
    private var activeRecording: Recording? = null
    private var isFinalizing: Boolean = false
    private var deleteOnFinalize: Boolean = false
    private var lastFile: File? = null

    @SuppressLint("MissingPermission")
    fun startRecording(
        includeAudio: Boolean,
        onFinalized: (path: String?, error: String?) -> Unit
    ): Boolean {
        val capture = videoCapture ?: return false
        synchronized(stateLock) {
            if (activeRecording != null || isFinalizing) {
                return false
            }
            deleteOnFinalize = false
            isFinalizing = false
        }

        val dir = File(context.filesDir, "play_takes").apply { if (!exists()) mkdirs() }
        val file = File(dir, "play_video_${UUID.randomUUID()}.mp4")
        synchronized(stateLock) {
            lastFile = file
        }

        val outputOptions = FileOutputOptions.Builder(file).build()
        return try {
            var pending = capture.output.prepareRecording(context, outputOptions)
            if (includeAudio) {
                pending = pending.withAudioEnabled()
            }
            val recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    val shouldDelete: Boolean
                    synchronized(stateLock) {
                        shouldDelete = deleteOnFinalize
                        activeRecording = null
                        isFinalizing = false
                        deleteOnFinalize = false
                    }
                    val isLimitReached =
                        event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
                            event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
                    if (shouldDelete) {
                        runCatching { if (file.exists()) file.delete() }
                        synchronized(stateLock) {
                            if (lastFile == file) lastFile = null
                        }
                        onFinalized(null, null)
                    } else if (event.hasError() && !isLimitReached) {
                        runCatching { if (file.exists()) file.delete() }
                        synchronized(stateLock) {
                            if (lastFile == file) lastFile = null
                        }
                        onFinalized(null, "Video recording error (${event.error}).")
                    } else if (!file.exists() || file.length() <= 0L) {
                        runCatching { if (file.exists()) file.delete() }
                        synchronized(stateLock) {
                            if (lastFile == file) lastFile = null
                        }
                        onFinalized(null, "No video data was captured.")
                    } else {
                        onFinalized(file.absolutePath, null)
                    }
                }
            }
            synchronized(stateLock) {
                activeRecording = recording
            }
            true
        } catch (e: Exception) {
            runCatching { if (file.exists()) file.delete() }
            synchronized(stateLock) {
                activeRecording = null
                isFinalizing = false
                if (lastFile == file) lastFile = null
            }
            onFinalized(null, e.message ?: "Unable to start video recording.")
            false
        }
    }

    fun stopRecording() {
        val recordingToStop = synchronized(stateLock) {
            val current = activeRecording ?: return
            if (isFinalizing) return
            isFinalizing = true
            current
        }
        runCatching { recordingToStop.stop() }.onFailure {
            synchronized(stateLock) {
                isFinalizing = false
            }
        }
    }

    fun deleteLastTake() {
        val fileToDeleteNow: File?
        val shouldStop: Boolean
        synchronized(stateLock) {
            if (activeRecording != null || isFinalizing) {
                deleteOnFinalize = true
                shouldStop = !isFinalizing
                fileToDeleteNow = null
            } else {
                shouldStop = false
                fileToDeleteNow = lastFile
                lastFile = null
            }
        }
        if (shouldStop) {
            stopRecording()
        } else {
            runCatching { fileToDeleteNow?.delete() }
        }
    }
}

@Composable
fun PlayCameraPreview(
    modifier: Modifier = Modifier,
    enableVideoCapture: Boolean = false,
    recorderController: PlayVideoRecorderController? = null,
    onCameraError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner, enableVideoCapture, recorderController) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var providerRef: ProcessCameraProvider? = null
        var disposed = false

        cameraProviderFuture.addListener({
            if (disposed) return@addListener
            try {
                val provider = cameraProviderFuture.get()
                providerRef = provider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val selector = CameraSelector.Builder()
                    .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                    .build()
                provider.unbindAll()
                if (enableVideoCapture) {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.SD))
                        .build()
                    val videoCapture = VideoCapture.withOutput(recorder)
                    recorderController?.videoCapture = videoCapture
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                } else {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview)
                }
            } catch (e: Exception) {
                onCameraError(e.message ?: "Camera preview unavailable.")
            }
        }, executor)

        onDispose {
            disposed = true
            recorderController?.stopRecording()
            recorderController?.videoCapture = null
            runCatching { providerRef?.unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
fun PlayLocalVideoPlayer(
    videoPath: String,
    modifier: Modifier = Modifier,
    onPlaybackError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    // lifecycle-runtime-compose is pinned to 2.7.0 in app/build.gradle.kts, where
    // androidx.lifecycle.compose.LocalLifecycleOwner does not yet exist (added in 2.8.0).
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPlaybackError by rememberUpdatedState(onPlaybackError)
    var exoPlayer by remember(videoPath) { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(videoPath, lifecycleOwner) {
        val file = File(videoPath)
        if (!file.exists()) {
            latestOnPlaybackError("Video file not found.")
            return@DisposableEffect onDispose {
                exoPlayer = null
            }
        }

        val playerListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                latestOnPlaybackError(error.message ?: "Unable to play video.")
            }
        }

        val player = ExoPlayer.Builder(context).build().apply {
            addListener(playerListener)
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
        exoPlayer = player

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            player.removeListener(playerListener)
            player.release()
            exoPlayer = null
        }
    }

    AndroidView(
        factory = { ctx ->
            val inflated = android.view.LayoutInflater.from(ctx)
                .inflate(com.yash.futureyou.R.layout.view_texture_player, null, false) as PlayerView
            inflated.apply {
                useController = true
                player = exoPlayer
            }
        },
        update = { view ->
            view.player = exoPlayer
        },
        modifier = modifier
    )
}
