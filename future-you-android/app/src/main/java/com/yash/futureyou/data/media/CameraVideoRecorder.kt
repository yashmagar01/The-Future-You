package com.yash.futureyou.data.media

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.StatFs
import android.util.Log
import android.view.Surface
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.AudioStats
import androidx.camera.video.FallbackStrategy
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class VideoCaptureQuality(val label: String, val resolutionLabel: String) {
    HD_720P("720p", "HD"),
    FHD_1080P("1080p", "Full HD")
}

enum class CameraLensOption {
    FRONT,
    BACK
}

enum class VideoAudioSourceMode(val androidSource: Int, val label: String) {
    MIC(MediaRecorder.AudioSource.MIC, "MIC"),
    CAMCORDER(MediaRecorder.AudioSource.CAMCORDER, "CAMCORDER")
}

data class CameraRecordingTelemetry(
    val durationMs: Long,
    val recordedBytes: Long,
    val audioAmplitude: Float,
    val isPaused: Boolean,
    val audioState: Int = AudioStats.AUDIO_STATE_ACTIVE,
    val peakAudioAmplitude: Float = 0f,
    val hasAudibleSample: Boolean = false,
    val audioIssueMessage: String? = null
)

data class CameraCaptureResult(
    val filePath: String?,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val errorCode: String?,
    val errorMessage: String?,
    val finalAudioState: Int = AudioStats.AUDIO_STATE_DISABLED,
    val peakAudioAmplitude: Float = 0f,
    val audibleSampleRatio: Float = 0f,
    val audioErrorCause: String? = null,
    val audioSourceUsed: String = "unknown",
    val wasAudioRequested: Boolean = true
) {
    val isSuccess: Boolean
        get() = filePath != null && errorCode == null
}

data class CameraCapabilities(
    val hasFrontCamera: Boolean,
    val hasBackCamera: Boolean,
    val supportedQualities: List<VideoCaptureQuality>
)

object CameraCaptureErrorCodes {
    const val CAMERA_ERROR = "CAMERA_ERROR"
    const val MIC_ERROR = "MIC_ERROR"
    const val STORAGE_FULL = "STORAGE_FULL"
    const val INSUFFICIENT_STORAGE = "INSUFFICIENT_STORAGE"
    const val ENCODING_ERROR = "ENCODING_ERROR"
    const val NO_VALID_DATA = "NO_VALID_DATA"
    const val ALREADY_RECORDING = "ALREADY_RECORDING"
    const val NOT_BOUND = "NOT_BOUND"
    const val PERMISSION_DENIED = "PERMISSION_DENIED"
    const val CANCELLED = "CANCELLED"
}

/**
 * Reusable portrait-first CameraX 1.4.2 video + audio capture controller for Reflections.
 * Uses CameraX's single audio pipeline for both encoding and real-time mic amplitude telemetry
 * so there is no AudioRecord microphone contention.
 */
class ReflectionVideoCaptureController(private val context: Context) {

    private val appContext = context.applicationContext
    private val stateLock = Any()

    @Volatile
    private var providerRef: ProcessCameraProvider? = null

    @Volatile
    private var previewUseCase: Preview? = null

    @Volatile
    private var videoCaptureUseCase: VideoCapture<Recorder>? = null

    private var boundUseCases: List<UseCase> = emptyList()
    private var bindGeneration: Long = 0L

    private var activeRecording: Recording? = null
    private var uncommittedFile: File? = null
    private var isFinalizingState: Boolean = false
    private var isPausedState: Boolean = false
    private var cancelRequested: Boolean = false
    private var pendingUnbindAfterFinalize: Boolean = false
    private var micErrorDetected: Boolean = false
    private var lastAudioState: Int = AudioStats.AUDIO_STATE_DISABLED
    private var lastAudioErrorCause: String? = null
    private var peakAudioAmplitude: Float = 0f
    private var totalAudioStatusTicks: Int = 0
    private var audibleStatusTicks: Int = 0
    private var activeAudioSourceUsed: String = VideoAudioSourceMode.MIC.label
    private var lastCaptureRequestedAudio: Boolean = true
    private var lastDurationMs: Long = 0L
    private var lastRecordedBytes: Long = 0L

    private val _capabilitiesFlow = MutableStateFlow(
        CameraCapabilities(
            hasFrontCamera = false,
            hasBackCamera = false,
            supportedQualities = emptyList()
        )
    )
    val capabilitiesFlow: StateFlow<CameraCapabilities> = _capabilitiesFlow.asStateFlow()

    val capabilities: CameraCapabilities
        get() = _capabilitiesFlow.value

    var currentLens: CameraLensOption = CameraLensOption.FRONT
        private set

    var currentQuality: VideoCaptureQuality = VideoCaptureQuality.HD_720P
        private set

    var audioSourceMode: VideoAudioSourceMode = VideoAudioSourceMode.MIC
        private set

    val isRecording: Boolean
        get() = synchronized(stateLock) { activeRecording != null && !isFinalizingState }

    val isPaused: Boolean
        get() = synchronized(stateLock) { activeRecording != null && isPausedState && !isFinalizingState }

    val isFinalizing: Boolean
        get() = synchronized(stateLock) { isFinalizingState }

    val currentOutputFile: File?
        get() = synchronized(stateLock) { uncommittedFile }

    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lens: CameraLensOption = CameraLensOption.FRONT,
        quality: VideoCaptureQuality = VideoCaptureQuality.HD_720P,
        audioSource: VideoAudioSourceMode = VideoAudioSourceMode.MIC,
        onCapabilitiesChanged: (CameraCapabilities) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        synchronized(stateLock) {
            if (activeRecording != null || isFinalizingState) {
                val activePreview = previewUseCase
                if (activeRecording != null && activePreview != null) {
                    runCatching {
                        activePreview.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    return
                }
                onError("Finish or stop the current recording before changing camera settings.")
                return
            }
        }

        val generation = synchronized(stateLock) {
            bindGeneration += 1L
            bindGeneration
        }
        val executor = ContextCompat.getMainExecutor(appContext)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(appContext)

        cameraProviderFuture.addListener({
            val isStale = synchronized(stateLock) { generation != bindGeneration }
            if (isStale) return@addListener

            synchronized(stateLock) {
                if (activeRecording != null || isFinalizingState) {
                    return@addListener
                }
            }

            try {
                val provider = cameraProviderFuture.get()
                providerRef = provider

                val hasFront = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                }.getOrDefault(false)
                val hasBack = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                }.getOrDefault(false)

                if (!hasFront && !hasBack) {
                    val emptyCaps = CameraCapabilities(
                        hasFrontCamera = false,
                        hasBackCamera = false,
                        supportedQualities = emptyList()
                    )
                    _capabilitiesFlow.value = emptyCaps
                    onCapabilitiesChanged(emptyCaps)
                    onError("No camera is available on this device.")
                    return@addListener
                }

                val resolvedLens = when (lens) {
                    CameraLensOption.FRONT -> if (hasFront) CameraLensOption.FRONT else CameraLensOption.BACK
                    CameraLensOption.BACK -> if (hasBack) CameraLensOption.BACK else CameraLensOption.FRONT
                }
                val selector = when (resolvedLens) {
                    CameraLensOption.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
                    CameraLensOption.BACK -> CameraSelector.DEFAULT_BACK_CAMERA
                }

                val cameraInfo: CameraInfo = provider.getCameraInfo(selector)
                val supportedCameraQualities = runCatching {
                    Recorder.getVideoCapabilities(cameraInfo).getSupportedQualities(DynamicRange.SDR)
                }.getOrDefault(emptyList())

                val supportedAppQualities = buildList {
                    val supportsHdOrFallback = supportedCameraQualities.isEmpty() ||
                        Quality.HD in supportedCameraQualities ||
                        Quality.SD in supportedCameraQualities ||
                        Quality.LOWEST in supportedCameraQualities
                    if (supportsHdOrFallback) {
                        add(VideoCaptureQuality.HD_720P)
                    }
                    if (Quality.FHD in supportedCameraQualities) {
                        add(VideoCaptureQuality.FHD_1080P)
                    }
                }

                val resolvedQuality = when {
                    quality == VideoCaptureQuality.FHD_1080P &&
                        VideoCaptureQuality.FHD_1080P in supportedAppQualities -> VideoCaptureQuality.FHD_1080P
                    VideoCaptureQuality.HD_720P in supportedAppQualities -> VideoCaptureQuality.HD_720P
                    supportedAppQualities.isNotEmpty() -> supportedAppQualities.first()
                    else -> VideoCaptureQuality.HD_720P
                }

                val qualitySelector = when (resolvedQuality) {
                    VideoCaptureQuality.FHD_1080P -> QualitySelector.fromOrderedList(
                        listOf(Quality.FHD, Quality.HD, Quality.SD, Quality.LOWEST),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                    )
                    VideoCaptureQuality.HD_720P -> QualitySelector.fromOrderedList(
                        listOf(Quality.HD, Quality.SD, Quality.LOWEST),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                    )
                }

                val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
                val preview = Preview.Builder()
                    .setTargetRotation(rotation)
                    .build()
                    .also { it.setSurfaceProvider(previewView.surfaceProvider) }

                val recorderBuilder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .setAspectRatio(AspectRatio.RATIO_16_9)
                val resolvedAudioSourceUsed = applyAudioSourceSafely(recorderBuilder, audioSource)
                val recorder = recorderBuilder.build()

                val videoCapture = VideoCapture.withOutput(recorder).apply {
                    targetRotation = rotation
                }

                unbindBoundUseCases(provider)

                provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)

                synchronized(stateLock) {
                    previewUseCase = preview
                    videoCaptureUseCase = videoCapture
                    boundUseCases = listOf(preview, videoCapture)
                    currentLens = resolvedLens
                    currentQuality = resolvedQuality
                    audioSourceMode = audioSource
                    activeAudioSourceUsed = resolvedAudioSourceUsed
                    pendingUnbindAfterFinalize = false
                }
                Log.i(
                    TAG,
                    "Bound CameraX lens=$resolvedLens quality=$resolvedQuality audioSource=$resolvedAudioSourceUsed"
                )

                val updatedCaps = CameraCapabilities(
                    hasFrontCamera = hasFront,
                    hasBackCamera = hasBack,
                    supportedQualities = supportedAppQualities
                )
                _capabilitiesFlow.value = updatedCaps
                onCapabilitiesChanged(updatedCaps)
            } catch (e: Exception) {
                onError(e.message ?: "Unable to start camera preview.")
            }
        }, executor)
    }

    fun updateTargetRotation(rotation: Int) {
        synchronized(stateLock) {
            previewUseCase?.targetRotation = rotation
            videoCaptureUseCase?.targetRotation = rotation
        }
    }

    /**
     * Selectively unbinds only use cases owned by this controller.
     * If a capture is active and [stopActiveCapture] is false, unbinding is skipped so the
     * ongoing capture is not corrupted; if [stopActiveCapture] is true, stop is requested and
     * unbinding is deferred until CameraX emits VideoRecordEvent.Finalize.
     */
    fun unbind(stopActiveCapture: Boolean = false) {
        val shouldStop: Boolean
        val providerToUnbind: ProcessCameraProvider?
        synchronized(stateLock) {
            bindGeneration += 1L
            val activeOrFinalizing = activeRecording != null || isFinalizingState
            if (activeOrFinalizing) {
                if (stopActiveCapture) {
                    pendingUnbindAfterFinalize = true
                    shouldStop = !isFinalizingState
                } else {
                    shouldStop = false
                }
                providerToUnbind = null
            } else {
                shouldStop = false
                providerToUnbind = providerRef
            }
        }

        if (shouldStop) {
            stopRecording()
        } else if (providerToUnbind != null) {
            unbindBoundUseCases(providerToUnbind)
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        userScope: String,
        includeAudio: Boolean = true,
        maxDurationMs: Long = DEFAULT_MAX_DURATION_MS,
        maxFileSizeBytes: Long = DEFAULT_MAX_FILE_SIZE_BYTES,
        onTelemetry: (CameraRecordingTelemetry) -> Unit = {},
        onStarted: () -> Unit = {},
        onFinalized: (CameraCaptureResult) -> Unit
    ): Boolean {
        val capture: VideoCapture<Recorder>
        synchronized(stateLock) {
            if (activeRecording != null || isFinalizingState) {
                onFinalized(
                    CameraCaptureResult(
                        filePath = null,
                        durationMs = 0L,
                        fileSizeBytes = 0L,
                        errorCode = CameraCaptureErrorCodes.ALREADY_RECORDING,
                        errorMessage = "A recording is already in progress."
                    )
                )
                return false
            }
            val currentCapture = videoCaptureUseCase
            if (currentCapture == null) {
                onFinalized(
                    CameraCaptureResult(
                        filePath = null,
                        durationMs = 0L,
                        fileSizeBytes = 0L,
                        errorCode = CameraCaptureErrorCodes.NOT_BOUND,
                        errorMessage = "Camera is not ready yet. Please wait a moment and try again."
                    )
                )
                return false
            }
            capture = currentCapture
        }

        if (includeAudio &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onFinalized(
                CameraCaptureResult(
                    filePath = null,
                    durationMs = 0L,
                    fileSizeBytes = 0L,
                    errorCode = CameraCaptureErrorCodes.PERMISSION_DENIED,
                    errorMessage = "Microphone permission is required to record audio with your reflection."
                )
            )
            return false
        }

        if (!hasSufficientStorage(appContext)) {
            onFinalized(
                CameraCaptureResult(
                    filePath = null,
                    durationMs = 0L,
                    fileSizeBytes = 0L,
                    errorCode = CameraCaptureErrorCodes.INSUFFICIENT_STORAGE,
                    errorMessage = "At least 50 MB of free storage is required to record a video reflection."
                )
            )
            return false
        }

        val outputFile = try {
            createOutputFile(appContext, userScope)
        } catch (e: Exception) {
            onFinalized(
                CameraCaptureResult(
                    filePath = null,
                    durationMs = 0L,
                    fileSizeBytes = 0L,
                    errorCode = CameraCaptureErrorCodes.STORAGE_FULL,
                    errorMessage = e.message ?: "Unable to prepare storage for this recording."
                )
            )
            return false
        }

        val outputOptionsBuilder = FileOutputOptions.Builder(outputFile)
        if (maxFileSizeBytes > 0L) {
            outputOptionsBuilder.setFileSizeLimit(maxFileSizeBytes)
        }
        if (maxDurationMs > 0L) {
            outputOptionsBuilder.setDurationLimitMillis(maxDurationMs)
        }
        val outputOptions = outputOptionsBuilder.build()

        synchronized(stateLock) {
            uncommittedFile = outputFile
            isFinalizingState = false
            isPausedState = false
            cancelRequested = false
            micErrorDetected = false
            lastAudioState = if (includeAudio) AudioStats.AUDIO_STATE_ACTIVE else AudioStats.AUDIO_STATE_DISABLED
            lastAudioErrorCause = null
            peakAudioAmplitude = 0f
            totalAudioStatusTicks = 0
            audibleStatusTicks = 0
            lastCaptureRequestedAudio = includeAudio
            lastDurationMs = 0L
            lastRecordedBytes = 0L
        }

        Log.i(
            TAG,
            "Starting recording file=${outputFile.name} includeAudio=$includeAudio " +
                "audioSource=$activeAudioSourceUsed maxBytes=$maxFileSizeBytes maxDurationMs=$maxDurationMs"
        )

        return try {
            var pending = capture.output.prepareRecording(appContext, outputOptions)
            if (includeAudio) {
                pending = pending.withAudioEnabled()
            }
            val recording = pending.start(ContextCompat.getMainExecutor(appContext)) { event ->
                handleVideoRecordEvent(
                    event = event,
                    outputFile = outputFile,
                    maxDurationMs = maxDurationMs,
                    onTelemetry = onTelemetry,
                    onStarted = onStarted,
                    onFinalized = onFinalized
                )
            }
            synchronized(stateLock) {
                activeRecording = recording
            }
            true
        } catch (e: SecurityException) {
            cleanupFailedStart(outputFile)
            onFinalized(
                CameraCaptureResult(
                    filePath = null,
                    durationMs = 0L,
                    fileSizeBytes = 0L,
                    errorCode = CameraCaptureErrorCodes.PERMISSION_DENIED,
                    errorMessage = "Camera or microphone permission was denied."
                )
            )
            false
        } catch (e: Exception) {
            cleanupFailedStart(outputFile)
            onFinalized(
                CameraCaptureResult(
                    filePath = null,
                    durationMs = 0L,
                    fileSizeBytes = 0L,
                    errorCode = CameraCaptureErrorCodes.CAMERA_ERROR,
                    errorMessage = e.message ?: "Unable to start video recording."
                )
            )
            false
        }
    }

    fun pauseRecording(): Boolean {
        val recording = synchronized(stateLock) {
            if (activeRecording == null || isFinalizingState || isPausedState) return false
            activeRecording
        } ?: return false
        return runCatching {
            recording.pause()
            true
        }.getOrDefault(false)
    }

    fun resumeRecording(): Boolean {
        val recording = synchronized(stateLock) {
            if (activeRecording == null || isFinalizingState || !isPausedState) return false
            activeRecording
        } ?: return false
        return runCatching {
            recording.resume()
            true
        }.getOrDefault(false)
    }

    fun stopRecording(): Boolean {
        val recording = synchronized(stateLock) {
            val current = activeRecording ?: return false
            if (isFinalizingState) return true
            isFinalizingState = true
            current
        }
        return runCatching {
            recording.stop()
            true
        }.getOrElse {
            synchronized(stateLock) {
                isFinalizingState = false
            }
            false
        }
    }

    /**
     * Cancels an active capture and deletes the uncommitted output file only after CameraX emits
     * VideoRecordEvent.Finalize. Already-finalized saved files are never deleted here.
     */
    fun cancelAndDelete(): Boolean {
        val active: Recording?
        val fileToDeleteNow: File?
        synchronized(stateLock) {
            active = activeRecording
            if (active != null) {
                cancelRequested = true
                fileToDeleteNow = null
            } else if (!isFinalizingState && uncommittedFile != null) {
                fileToDeleteNow = uncommittedFile
                uncommittedFile = null
                cancelRequested = false
            } else {
                fileToDeleteNow = null
            }
        }
        if (active != null) {
            return stopRecording()
        }
        return fileToDeleteNow?.let { deleteQuietly(it) } ?: false
    }

    /**
     * Safely deletes a recording file strictly inside this app's private recordings directory.
     */
    fun deleteRecordingFile(filePath: String?): Boolean {
        if (filePath.isNullOrBlank()) return false
        return runCatching {
            val root = File(appContext.filesDir, RECORDINGS_ROOT_DIR).canonicalFile
            val target = File(filePath).canonicalFile
            if (target.path.startsWith(root.path + File.separator) && target.exists()) {
                target.delete()
            } else {
                false
            }
        }.getOrDefault(false)
    }

    private fun handleVideoRecordEvent(
        event: VideoRecordEvent,
        outputFile: File,
        maxDurationMs: Long,
        onTelemetry: (CameraRecordingTelemetry) -> Unit,
        onStarted: () -> Unit,
        onFinalized: (CameraCaptureResult) -> Unit
    ) {
        when (event) {
            is VideoRecordEvent.Start -> {
                synchronized(stateLock) {
                    isPausedState = false
                }
                onTelemetry(
                    CameraRecordingTelemetry(
                        durationMs = 0L,
                        recordedBytes = 0L,
                        audioAmplitude = 0f,
                        isPaused = false
                    )
                )
                onStarted()
            }

            is VideoRecordEvent.Pause -> {
                val stats = event.recordingStats
                val durationMs = TimeUnit.NANOSECONDS.toMillis(stats.recordedDurationNanos).coerceAtLeast(0L)
                val bytes = stats.numBytesRecorded.coerceAtLeast(0L)
                synchronized(stateLock) {
                    isPausedState = true
                    lastDurationMs = maxOf(lastDurationMs, durationMs)
                    lastRecordedBytes = maxOf(lastRecordedBytes, bytes)
                }
                onTelemetry(
                    CameraRecordingTelemetry(
                        durationMs = durationMs,
                        recordedBytes = bytes,
                        audioAmplitude = 0f,
                        isPaused = true
                    )
                )
            }

            is VideoRecordEvent.Resume -> {
                val stats = event.recordingStats
                val durationMs = TimeUnit.NANOSECONDS.toMillis(stats.recordedDurationNanos).coerceAtLeast(0L)
                val bytes = stats.numBytesRecorded.coerceAtLeast(0L)
                synchronized(stateLock) {
                    isPausedState = false
                    lastDurationMs = maxOf(lastDurationMs, durationMs)
                    lastRecordedBytes = maxOf(lastRecordedBytes, bytes)
                }
                onTelemetry(
                    CameraRecordingTelemetry(
                        durationMs = durationMs,
                        recordedBytes = bytes,
                        audioAmplitude = 0f,
                        isPaused = false
                    )
                )
            }

            is VideoRecordEvent.Status -> {
                val stats = event.recordingStats
                val durationMs = TimeUnit.NANOSECONDS.toMillis(stats.recordedDurationNanos).coerceAtLeast(0L)
                val bytes = stats.numBytesRecorded.coerceAtLeast(0L)
                val audioStats = stats.audioStats
                val currentAudioState = audioStats.audioState
                val audioCause = audioStats.errorCause?.message ?: audioStats.errorCause?.javaClass?.simpleName
                val isPausedSnapshot: Boolean
                val shouldAutoStop: Boolean
                val peakSnapshot: Float
                val hasAudibleSnapshot: Boolean
                val prevAudioState: Int
                val amplitude: Float
                synchronized(stateLock) {
                    lastDurationMs = maxOf(lastDurationMs, durationMs)
                    lastRecordedBytes = maxOf(lastRecordedBytes, bytes)
                    prevAudioState = lastAudioState
                    lastAudioState = currentAudioState
                    if (audioCause != null) {
                        lastAudioErrorCause = audioCause
                    }
                    isPausedSnapshot = isPausedState
                    amplitude = if (isPausedSnapshot) {
                        0f
                    } else {
                        normalizeAudioAmplitude(audioStats.audioAmplitude, currentAudioState)
                    }
                    if (!isPausedSnapshot && lastCaptureRequestedAudio) {
                        totalAudioStatusTicks += 1
                        if (amplitude > peakAudioAmplitude) {
                            peakAudioAmplitude = amplitude
                        }
                        if (amplitude >= AUDIBLE_AMPLITUDE_THRESHOLD) {
                            audibleStatusTicks += 1
                        }
                    }
                    if (isErrorAudioState(currentAudioState)) {
                        micErrorDetected = true
                    }
                    peakSnapshot = peakAudioAmplitude
                    hasAudibleSnapshot = audibleStatusTicks > 0
                    shouldAutoStop = maxDurationMs > 0L && durationMs >= maxDurationMs && !isFinalizingState
                }
                if (prevAudioState != currentAudioState) {
                    Log.w(
                        TAG,
                        "AudioState changed $prevAudioState -> $currentAudioState " +
                            "(${audioStateName(currentAudioState)}) cause=${audioCause ?: "none"} " +
                            "durationMs=$durationMs peak=$peakSnapshot"
                    )
                }
                val audioIssue = if (lastCaptureRequestedAudio && isErrorAudioState(currentAudioState)) {
                    audioIssueMessageForState(currentAudioState, audioCause)
                } else {
                    null
                }
                onTelemetry(
                    CameraRecordingTelemetry(
                        durationMs = durationMs,
                        recordedBytes = bytes,
                        audioAmplitude = amplitude,
                        isPaused = isPausedSnapshot,
                        audioState = currentAudioState,
                        peakAudioAmplitude = peakSnapshot,
                        hasAudibleSample = hasAudibleSnapshot,
                        audioIssueMessage = audioIssue
                    )
                )
                if (shouldAutoStop) {
                    stopRecording()
                }
            }

            is VideoRecordEvent.Finalize -> {
                val durationMs: Long
                val wasCancelled: Boolean
                val hadMicError: Boolean
                val shouldUnbind: Boolean
                val provider: ProcessCameraProvider?
                val peakSnapshot: Float
                val audibleRatioSnapshot: Float
                val audioSourceSnapshot: String
                val requestedAudioSnapshot: Boolean
                val capturedAudioErrorCause: String?
                val finalAudioStats = event.recordingStats.audioStats
                val finalAudioState = finalAudioStats.audioState
                val finalAudioCause = finalAudioStats.errorCause?.message
                    ?: finalAudioStats.errorCause?.javaClass?.simpleName
                    ?: event.cause?.message
                synchronized(stateLock) {
                    val eventDurationMs = TimeUnit.NANOSECONDS
                        .toMillis(event.recordingStats.recordedDurationNanos)
                        .coerceAtLeast(0L)
                    durationMs = maxOf(eventDurationMs, lastDurationMs)
                    wasCancelled = cancelRequested
                    hadMicError = micErrorDetected || isErrorAudioState(finalAudioState)
                    shouldUnbind = pendingUnbindAfterFinalize
                    provider = providerRef
                    peakSnapshot = peakAudioAmplitude
                    audibleRatioSnapshot = if (totalAudioStatusTicks > 0) {
                        (audibleStatusTicks.toFloat() / totalAudioStatusTicks.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    audioSourceSnapshot = activeAudioSourceUsed
                    requestedAudioSnapshot = lastCaptureRequestedAudio
                    capturedAudioErrorCause = finalAudioCause ?: lastAudioErrorCause
                        ?: if (requestedAudioSnapshot && isErrorAudioState(finalAudioState)) {
                            audioIssueMessageForState(finalAudioState, null)
                        } else {
                            null
                        }

                    activeRecording = null
                    uncommittedFile = null
                    isFinalizingState = false
                    isPausedState = false
                    cancelRequested = false
                    micErrorDetected = false
                    pendingUnbindAfterFinalize = false
                    lastDurationMs = 0L
                    lastRecordedBytes = 0L
                    peakAudioAmplitude = 0f
                    totalAudioStatusTicks = 0
                    audibleStatusTicks = 0
                    lastAudioErrorCause = null
                }

                Log.i(
                    TAG,
                    "Finalize error=${event.error} cause=${event.cause?.message ?: "none"} " +
                        "audioState=${audioStateName(finalAudioState)} audioError=${capturedAudioErrorCause ?: "none"} " +
                        "audioSource=$audioSourceSnapshot peak=$peakSnapshot audibleRatio=$audibleRatioSnapshot " +
                        "durationMs=$durationMs bytes=${outputFile.takeIf { it.exists() }?.length() ?: 0L}"
                )

                val result = buildFinalizeResult(
                    event = event,
                    outputFile = outputFile,
                    durationMs = durationMs,
                    wasCancelled = wasCancelled,
                    hadMicError = hadMicError,
                    finalAudioState = finalAudioState,
                    peakAmplitude = peakSnapshot,
                    audibleSampleRatio = audibleRatioSnapshot,
                    audioErrorCause = capturedAudioErrorCause,
                    audioSourceUsed = audioSourceSnapshot,
                    wasAudioRequested = requestedAudioSnapshot
                )

                if (shouldUnbind && provider != null) {
                    unbindBoundUseCases(provider)
                }

                onFinalized(result)
            }
        }
    }

    private fun buildFinalizeResult(
        event: VideoRecordEvent.Finalize,
        outputFile: File,
        durationMs: Long,
        wasCancelled: Boolean,
        hadMicError: Boolean,
        finalAudioState: Int,
        peakAmplitude: Float,
        audibleSampleRatio: Float,
        audioErrorCause: String?,
        audioSourceUsed: String,
        wasAudioRequested: Boolean
    ): CameraCaptureResult {
        if (wasCancelled) {
            deleteQuietly(outputFile)
            return CameraCaptureResult(
                filePath = null,
                durationMs = 0L,
                fileSizeBytes = 0L,
                errorCode = CameraCaptureErrorCodes.CANCELLED,
                errorMessage = null,
                finalAudioState = finalAudioState,
                peakAudioAmplitude = peakAmplitude,
                audibleSampleRatio = audibleSampleRatio,
                audioErrorCause = audioErrorCause,
                audioSourceUsed = audioSourceUsed,
                wasAudioRequested = wasAudioRequested
            )
        }

        val isLimitReached = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
            event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED

        if (!event.hasError() || isLimitReached) {
            val sizeBytes = outputFile.takeIf { it.exists() }?.length() ?: 0L
            return if (sizeBytes > 0L) {
                CameraCaptureResult(
                    filePath = outputFile.absolutePath,
                    durationMs = durationMs,
                    fileSizeBytes = sizeBytes,
                    errorCode = null,
                    errorMessage = null,
                    finalAudioState = finalAudioState,
                    peakAudioAmplitude = peakAmplitude,
                    audibleSampleRatio = audibleSampleRatio,
                    audioErrorCause = audioErrorCause,
                    audioSourceUsed = audioSourceUsed,
                    wasAudioRequested = wasAudioRequested
                )
            } else {
                deleteQuietly(outputFile)
                CameraCaptureResult(
                    filePath = null,
                    durationMs = 0L,
                    fileSizeBytes = 0L,
                    errorCode = CameraCaptureErrorCodes.NO_VALID_DATA,
                    errorMessage = "No video data was captured. Please try recording again.",
                    finalAudioState = finalAudioState,
                    peakAudioAmplitude = peakAmplitude,
                    audibleSampleRatio = audibleSampleRatio,
                    audioErrorCause = audioErrorCause,
                    audioSourceUsed = audioSourceUsed,
                    wasAudioRequested = wasAudioRequested
                )
            }
        }

        deleteQuietly(outputFile)
        val (code, message) = mapFinalizeError(event.error, hadMicError)
        return CameraCaptureResult(
            filePath = null,
            durationMs = durationMs,
            fileSizeBytes = 0L,
            errorCode = code,
            errorMessage = message,
            finalAudioState = finalAudioState,
            peakAudioAmplitude = peakAmplitude,
            audibleSampleRatio = audibleSampleRatio,
            audioErrorCause = audioErrorCause,
            audioSourceUsed = audioSourceUsed,
            wasAudioRequested = wasAudioRequested
        )
    }

    private fun mapFinalizeError(error: Int, hadMicError: Boolean): Pair<String, String> {
        return when (error) {
            VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE ->
                CameraCaptureErrorCodes.STORAGE_FULL to
                    "Your device ran out of storage space. Free up space and try again."
            VideoRecordEvent.Finalize.ERROR_INVALID_OUTPUT_OPTIONS ->
                CameraCaptureErrorCodes.STORAGE_FULL to
                    "Unable to save the recording file. Please check available storage."
            VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED ->
                CameraCaptureErrorCodes.ENCODING_ERROR to
                    "Video encoding failed. Try switching to 720p and recording again."
            VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA ->
                CameraCaptureErrorCodes.NO_VALID_DATA to
                    "No video data was captured. Please try recording again."
            VideoRecordEvent.Finalize.ERROR_RECORDER_ERROR,
            VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE,
            VideoRecordEvent.Finalize.ERROR_RECORDING_GARBAGE_COLLECTED,
            VideoRecordEvent.Finalize.ERROR_UNKNOWN -> {
                if (hadMicError) {
                    CameraCaptureErrorCodes.MIC_ERROR to
                        "Microphone encountered an error while recording. Check microphone access and try again."
                } else {
                    CameraCaptureErrorCodes.CAMERA_ERROR to
                        "Camera recording was interrupted. Please try again."
                }
            }
            else ->
                CameraCaptureErrorCodes.CAMERA_ERROR to
                    "Video recording failed. Please try again."
        }
    }

    private fun cleanupFailedStart(outputFile: File) {
        synchronized(stateLock) {
            activeRecording = null
            uncommittedFile = null
            isFinalizingState = false
            isPausedState = false
            cancelRequested = false
            micErrorDetected = false
            lastDurationMs = 0L
            lastRecordedBytes = 0L
        }
        deleteQuietly(outputFile)
    }

    private fun unbindBoundUseCases(provider: ProcessCameraProvider) {
        val toUnbind: Array<UseCase>
        synchronized(stateLock) {
            toUnbind = boundUseCases.toTypedArray()
            boundUseCases = emptyList()
            previewUseCase = null
            videoCaptureUseCase = null
        }
        if (toUnbind.isNotEmpty()) {
            runCatching { provider.unbind(*toUnbind) }
        }
    }

    companion object {
        private const val TAG = "ReflectionCapture"
        const val AUDIBLE_AMPLITUDE_THRESHOLD: Float = 0.004f
        const val DEFAULT_MAX_DURATION_MS: Long = 5L * 60L * 1000L
        const val DEFAULT_MAX_FILE_SIZE_BYTES: Long = 49L * 1024L * 1024L
        const val MIN_REQUIRED_STORAGE_BYTES: Long = 50L * 1024L * 1024L
        const val RECORDINGS_ROOT_DIR: String = "recordings"

        private val directoryLock = Any()

        /**
         * Configures CameraX Recorder's AudioSource. CameraX 1.4.2 hardcodes
         * MediaRecorder.AudioSource.CAMCORDER (5) for public callers, which captured
         * -80.3 dBFS noise floor on Vivo V2065 / MediaTek HAL. Defaulting to MIC (1)
         * avoids that defect while falling back cleanly if the restricted API fails.
         */
        @SuppressLint("RestrictedApi")
        private fun applyAudioSourceSafely(
            builder: Recorder.Builder,
            preferred: VideoAudioSourceMode
        ): String {
            return runCatching {
                builder.setAudioSource(preferred.androidSource)
                preferred.label
            }.getOrElse { err ->
                Log.w(TAG, "Unable to set audioSource=${preferred.label}, falling back to default: ${err.message}")
                "DEFAULT_CAMCORDER"
            }
        }

        fun isErrorAudioState(audioState: Int): Boolean =
            audioState == AudioStats.AUDIO_STATE_SOURCE_SILENCED ||
                audioState == AudioStats.AUDIO_STATE_ENCODER_ERROR ||
                audioState == AudioStats.AUDIO_STATE_SOURCE_ERROR ||
                audioState == AudioStats.AUDIO_STATE_MUTED ||
                audioState == AudioStats.AUDIO_STATE_DISABLED

        fun audioStateName(audioState: Int): String = when (audioState) {
            AudioStats.AUDIO_STATE_ACTIVE -> "ACTIVE"
            AudioStats.AUDIO_STATE_DISABLED -> "DISABLED"
            AudioStats.AUDIO_STATE_SOURCE_SILENCED -> "SOURCE_SILENCED"
            AudioStats.AUDIO_STATE_ENCODER_ERROR -> "ENCODER_ERROR"
            AudioStats.AUDIO_STATE_SOURCE_ERROR -> "SOURCE_ERROR"
            AudioStats.AUDIO_STATE_MUTED -> "MUTED"
            else -> "UNKNOWN($audioState)"
        }

        fun audioIssueMessageForState(audioState: Int, cause: String?): String {
            val suffix = cause?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            return when (audioState) {
                AudioStats.AUDIO_STATE_SOURCE_SILENCED ->
                    "Microphone input is silenced by the system or another app$suffix."
                AudioStats.AUDIO_STATE_MUTED ->
                    "Microphone is muted$suffix."
                AudioStats.AUDIO_STATE_SOURCE_ERROR ->
                    "Microphone hardware error$suffix."
                AudioStats.AUDIO_STATE_ENCODER_ERROR ->
                    "Audio encoder error$suffix."
                AudioStats.AUDIO_STATE_DISABLED ->
                    "Audio capture is disabled$suffix."
                else -> "Microphone issue detected$suffix."
            }
        }

        fun sanitizeUserScope(rawScope: String?): String {
            val cleaned = rawScope
                ?.trim()
                ?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                ?.replace("..", "_")
                ?.trim('_', '.')
                ?.take(64)
            return if (cleaned.isNullOrEmpty()) "local" else cleaned
        }

        fun recordingsDirectory(context: Context, userScope: String): File {
            val safeScope = sanitizeUserScope(userScope)
            return synchronized(directoryLock) {
                File(context.applicationContext.filesDir, "$RECORDINGS_ROOT_DIR/$safeScope").apply {
                    if (!exists()) {
                        mkdirs()
                    }
                }
            }
        }

        fun createOutputFile(context: Context, userScope: String): File {
            val dir = recordingsDirectory(context, userScope)
            return File(dir, "reflection_${UUID.randomUUID()}.mp4")
        }

        fun availableStorageBytes(context: Context): Long {
            return runCatching {
                StatFs(context.applicationContext.filesDir.absolutePath).availableBytes
            }.getOrDefault(0L)
        }

        fun hasSufficientStorage(
            context: Context,
            minBytes: Long = MIN_REQUIRED_STORAGE_BYTES
        ): Boolean = availableStorageBytes(context) >= minBytes

        fun normalizeAudioAmplitude(rawAmplitude: Double, audioState: Int): Float {
            if (audioState != AudioStats.AUDIO_STATE_ACTIVE) return 0f
            if (!rawAmplitude.isFinite() || rawAmplitude <= AudioStats.AUDIO_AMPLITUDE_NONE) return 0f
            return rawAmplitude.toFloat().coerceIn(0f, 1f)
        }

        private fun deleteQuietly(file: File): Boolean {
            return runCatching {
                if (file.exists()) file.delete() else false
            }.getOrDefault(false)
        }
    }
}

/**
 * Portrait-first Compose camera preview bound via [ReflectionVideoCaptureController].
 * Never deletes saved/finalized files on disposal, and only stops an active capture when
 * [stopActiveCaptureOnDispose] is explicitly set to true.
 */
@Composable
fun ReflectionCameraPreview(
    controller: ReflectionVideoCaptureController,
    modifier: Modifier = Modifier,
    lens: CameraLensOption = CameraLensOption.FRONT,
    quality: VideoCaptureQuality = VideoCaptureQuality.HD_720P,
    stopActiveCaptureOnDispose: Boolean = false,
    implementationMode: PreviewView.ImplementationMode = PreviewView.ImplementationMode.COMPATIBLE,
    scaleType: PreviewView.ScaleType = PreviewView.ScaleType.FILL_CENTER,
    onCapabilitiesChanged: (CameraCapabilities) -> Unit = {},
    onCameraError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    // lifecycle-runtime-compose is pinned to 2.7.0 in app/build.gradle.kts, where
    // androidx.lifecycle.compose.LocalLifecycleOwner does not yet exist (added in 2.8.0).
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnCapabilitiesChanged by rememberUpdatedState(onCapabilitiesChanged)
    val latestOnCameraError by rememberUpdatedState(onCameraError)

    val previewView = remember(context, implementationMode, scaleType) {
        PreviewView(context).apply {
            this.scaleType = scaleType
            this.implementationMode = implementationMode
        }
    }

    DisposableEffect(lifecycleOwner, controller, previewView, lens, quality) {
        controller.bind(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            lens = lens,
            quality = quality,
            onCapabilitiesChanged = { latestOnCapabilitiesChanged(it) },
            onError = { latestOnCameraError(it) }
        )

        onDispose {
            controller.unbind(stopActiveCapture = stopActiveCaptureOnDispose)
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
