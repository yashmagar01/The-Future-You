package com.yash.futureyou.presentation.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.media.CameraCapabilities
import com.yash.futureyou.data.media.CameraCaptureErrorCodes
import com.yash.futureyou.data.media.CameraCaptureResult
import com.yash.futureyou.data.media.CameraLensOption
import com.yash.futureyou.data.media.CameraRecordingTelemetry
import com.yash.futureyou.data.media.ReflectionVideoCaptureController
import com.yash.futureyou.data.media.VideoCaptureQuality
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.data.remote.AudioRecorderController
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.data.storage.MediaExportManager
import com.yash.futureyou.data.storage.MediaValidationResult
import com.yash.futureyou.data.storage.MediaValidator
import com.yash.futureyou.domain.model.AudioSignalStatus
import com.yash.futureyou.domain.model.ImportSource
import com.yash.futureyou.domain.model.MediaValidationState
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.presentation.components.CompanionMood
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlin.math.log10

enum class ReflectionCaptureStage {
    READY,
    RECORDING,
    PAUSED,
    FINALIZING,
    VALIDATING,
    PREVIEW,
    SAVING,
    ERROR
}

enum class CaptureMode {
    VIDEO,
    AUDIO_FALLBACK
}

object ReflectionCaptureDefaults {
    const val MAX_DURATION_MS: Long = ReflectionVideoCaptureController.DEFAULT_MAX_DURATION_MS // 300_000L (5 min)
    const val MAX_FILE_SIZE_BYTES: Long = MediaValidator.MAX_REFLECTION_UPLOAD_BYTES // 50 MB
    const val FILE_SIZE_MUX_MARGIN_BYTES: Long = 1L * 1024L * 1024L // Leave 1 MB headroom for MP4 moov atom
    const val MIN_STORAGE_BYTES: Long = MediaValidator.MAX_REFLECTION_UPLOAD_BYTES // Require >= 50 MB free
    const val LOW_STORAGE_WARNING_BYTES: Long = 100L * 1024L * 1024L
    const val WAVEFORM_SAMPLE_COUNT: Int = 18
    const val EFFECTIVE_CAMERA_MAX_BYTES: Long = MAX_FILE_SIZE_BYTES - FILE_SIZE_MUX_MARGIN_BYTES

    val DEFAULT_CATEGORIES: List<String> = listOf(
        "All",
        "Interview",
        "Clarity",
        "Storytelling",
        "Growth",
        "Reflection"
    )

    val EMPTY_WAVEFORM: List<Float> = List(WAVEFORM_SAMPLE_COUNT) { 0f }
}

data class RecordingUiState(
    val stage: ReflectionCaptureStage = ReflectionCaptureStage.READY,
    val captureMode: CaptureMode = CaptureMode.VIDEO,
    val importSource: ImportSource = ImportSource.CAPTURED,
    val sourceUri: String? = null,
    val prompt: String = "",
    val promptCategory: String = "Reflection",
    val selectedCategoryFilter: String = "All",
    val availableCategories: List<String> = ReflectionCaptureDefaults.DEFAULT_CATEGORIES,
    val lens: CameraLensOption = CameraLensOption.FRONT,
    val quality: VideoCaptureQuality = VideoCaptureQuality.HD_720P,
    val capabilities: CameraCapabilities = CameraCapabilities(
        hasFrontCamera = false,
        hasBackCamera = false,
        supportedQualities = emptyList()
    ),
    val durationMs: Long = 0L,
    val recordedBytes: Long = 0L,
    val audioAmplitude: Float = 0f,
    val hasAudibleSample: Boolean = false,
    val audioIssueMessage: String? = null,
    val waveformSamples: List<Float> = ReflectionCaptureDefaults.EMPTY_WAVEFORM,
    val maxDurationMs: Long = ReflectionCaptureDefaults.MAX_DURATION_MS,
    val maxFileSizeBytes: Long = ReflectionCaptureDefaults.MAX_FILE_SIZE_BYTES,
    val previewFilePath: String? = null,
    val validationResult: MediaValidationResult? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val saarthiMood: CompanionMood = CompanionMood.WELCOMING,
    val saarthiMessage: String = RecordingViewModel.saarthiMessageFor(
        ReflectionCaptureStage.READY,
        CaptureMode.VIDEO
    ),
    val showDiscardConfirm: Boolean = false,
    val leaveOnDiscardConfirm: Boolean = false,
    val showPermissionsSheet: Boolean = false,
    val savedRecordingId: String? = null,
    val isCameraDeniedPermanently: Boolean = false,
    val isMicDeniedPermanently: Boolean = false,
    val availableStorageBytes: Long = -1L,
    val limitReachedNote: String? = null,
    val cameraUnavailableDetected: Boolean = false
)

@HiltViewModel
class RecordingViewModel private constructor(
    private val recordingRepository: RecordingRepository,
    private val userProfileRepository: UserProfileRepository,
    private val recordingSyncRepository: RecordingSyncRepository,
    private val mediaValidator: MediaValidator?,
    private val mediaExportManager: MediaExportManager?,
    private val authSessionProvider: AuthSessionProvider?,
    private val audioRecorderManager: AudioRecorderController,
    @Suppress("unused") private val appPreferences: AppPreferences?,
    private val appContext: Context?,
    private val videoExportAction: (suspend (String) -> Unit)?,
    private val enqueueSyncAction: ((String) -> Unit)?,
    private val validateMediaAction: (suspend (File, Boolean) -> MediaValidationResult)?,
    private val deleteFileAction: ((String) -> Boolean)?,
    private val availableStorageProvider: (() -> Long)?,
    private val nowProvider: () -> Date,
    private val ioDispatcher: CoroutineDispatcher
) : ViewModel() {

    @Inject
    constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository,
        recordingSyncRepository: RecordingSyncRepository,
        mediaValidator: MediaValidator,
        mediaExportManager: MediaExportManager,
        authSessionProvider: AuthSessionProvider,
        audioRecorderManager: AudioRecorderController,
        appPreferences: AppPreferences,
        @ApplicationContext context: Context
    ) : this(
        recordingRepository = recordingRepository,
        userProfileRepository = userProfileRepository,
        recordingSyncRepository = recordingSyncRepository,
        mediaValidator = mediaValidator,
        mediaExportManager = mediaExportManager,
        authSessionProvider = authSessionProvider,
        audioRecorderManager = audioRecorderManager,
        appPreferences = appPreferences,
        appContext = context.applicationContext,
        videoExportAction = null,
        enqueueSyncAction = null,
        validateMediaAction = null,
        deleteFileAction = null,
        availableStorageProvider = null,
        nowProvider = { Date() },
        ioDispatcher = Dispatchers.IO
    )

    /** Compatibility constructor retained for existing JVM ViewModel unit tests. */
    constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository,
        audioRecorderManager: AudioRecorderController,
        recordingSyncRepository: RecordingSyncRepository
    ) : this(
        recordingRepository = recordingRepository,
        userProfileRepository = userProfileRepository,
        recordingSyncRepository = recordingSyncRepository,
        mediaValidator = null,
        mediaExportManager = null,
        authSessionProvider = null,
        audioRecorderManager = audioRecorderManager,
        appPreferences = null,
        appContext = null,
        videoExportAction = null,
        enqueueSyncAction = null,
        validateMediaAction = null,
        deleteFileAction = null,
        availableStorageProvider = null,
        nowProvider = { Date() },
        ioDispatcher = Dispatchers.IO
    )

    internal constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository,
        recordingSyncRepository: RecordingSyncRepository,
        audioRecorderManager: AudioRecorderController,
        authSessionProvider: AuthSessionProvider? = null,
        videoExportAction: (suspend (String) -> Unit)? = null,
        enqueueSyncAction: ((String) -> Unit)? = null,
        validateMediaAction: (suspend (File, Boolean) -> MediaValidationResult)? = null,
        deleteFileAction: ((String) -> Boolean)? = null,
        availableStorageProvider: (() -> Long)? = null,
        nowProvider: () -> Date = { Date() },
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ) : this(
        recordingRepository = recordingRepository,
        userProfileRepository = userProfileRepository,
        recordingSyncRepository = recordingSyncRepository,
        mediaValidator = null,
        mediaExportManager = null,
        authSessionProvider = authSessionProvider,
        audioRecorderManager = audioRecorderManager,
        appPreferences = null,
        appContext = null,
        videoExportAction = videoExportAction,
        enqueueSyncAction = enqueueSyncAction,
        validateMediaAction = validateMediaAction,
        deleteFileAction = deleteFileAction,
        availableStorageProvider = availableStorageProvider,
        nowProvider = nowProvider,
        ioDispatcher = ioDispatcher
    )

    val videoController: ReflectionVideoCaptureController by lazy {
        ReflectionVideoCaptureController(
            requireNotNull(appContext) { "Android Context is required for ReflectionVideoCaptureController." }
        )
    }

    private val recorderOwnerId = UUID.randomUUID().toString()
    private val savingGuard = AtomicBoolean(false)
    private val savedRecordingIdRef = AtomicReference<String?>(null)

    @Volatile
    private var savedFilePath: String? = null

    @Volatile
    private var cachedUserScope: String = Recording.LOCAL_SCOPE

    @Volatile
    private var ownsActiveAudioRecording: Boolean = false

    @Volatile
    private var audioSegmentStartMs: Long = 0L

    @Volatile
    private var audioAccumulatedMs: Long = 0L

    @Volatile
    private var audioMaxSizeStopRequested: Boolean = false

    private var audioTelemetryJob: Job? = null

    private var allPrompts: List<String> = getDefaultPrompts()
    private val _prompts = MutableStateFlow(allPrompts)
    val prompts: StateFlow<List<String>> = _prompts.asStateFlow()

    private val _currentPromptIndex = MutableStateFlow(0)
    val currentPromptIndex: StateFlow<Int> = _currentPromptIndex.asStateFlow()

    private val _audioPath = MutableStateFlow("")
    val audioPath: StateFlow<String> = _audioPath.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val initialPrompt = allPrompts.first()
    private val _uiState = MutableStateFlow(
        RecordingUiState(
            prompt = initialPrompt,
            promptCategory = classifyCategory(initialPrompt),
            availableStorageBytes = queryAvailableStorageBytes()
        )
    )
    val uiState: StateFlow<RecordingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = runCatching { userProfileRepository.getCurrent().firstOrNull() }.getOrNull()
            if (profile != null) {
                val personalized = buildPersonalizedPrompts(profile.selectedTopics, profile.primaryGoal)
                if (personalized.isNotEmpty()) {
                    allPrompts = personalized
                    applyCategoryFilter(_uiState.value.selectedCategoryFilter)
                }
            }
        }
        authSessionProvider?.let { provider ->
            viewModelScope.launch {
                provider.sessionState.collect { session ->
                    cachedUserScope = session.userId?.takeIf { it.isNotBlank() } ?: Recording.LOCAL_SCOPE
                }
            }
        }
    }

    fun getCurrentPrompt(): String {
        val list = _prompts.value
        return if (list.isNotEmpty()) list[_currentPromptIndex.value % list.size] else getDefaultPrompts().first()
    }

    fun getCurrentCategory(): String = classifyCategory(getCurrentPrompt())

    fun nextPrompt() {
        val list = _prompts.value
        if (list.isEmpty()) return
        val nextIdx = (_currentPromptIndex.value + 1) % list.size
        _currentPromptIndex.value = nextIdx
        val nextPrompt = list[nextIdx]
        _uiState.update {
            it.copy(
                prompt = nextPrompt,
                promptCategory = classifyCategory(nextPrompt)
            )
        }
    }

    fun selectCategory(category: String) {
        if (_uiState.value.stage != ReflectionCaptureStage.READY &&
            _uiState.value.stage != ReflectionCaptureStage.ERROR
        ) return
        applyCategoryFilter(category)
    }

    private fun applyCategoryFilter(category: String) {
        val filtered = if (category.equals("All", ignoreCase = true)) {
            allPrompts
        } else {
            allPrompts.filter { classifyCategory(it).equals(category, ignoreCase = true) }
                .ifEmpty { allPrompts }
        }
        _prompts.value = filtered
        _currentPromptIndex.value = 0
        val prompt = filtered.firstOrNull() ?: getDefaultPrompts().first()
        _uiState.update {
            it.copy(
                selectedCategoryFilter = category,
                prompt = prompt,
                promptCategory = classifyCategory(prompt)
            )
        }
    }

    fun setCaptureMode(mode: CaptureMode) {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.READY &&
            current.stage != ReflectionCaptureStage.ERROR
        ) return
        if (current.captureMode == mode && current.stage == ReflectionCaptureStage.READY) return
        _errorMessage.value = null
        _uiState.update {
            it.copy(
                captureMode = mode,
                stage = ReflectionCaptureStage.READY,
                durationMs = 0L,
                recordedBytes = 0L,
                audioAmplitude = 0f,
                waveformSamples = ReflectionCaptureDefaults.EMPTY_WAVEFORM,
                previewFilePath = null,
                validationResult = null,
                errorCode = null,
                errorMessage = null,
                limitReachedNote = null,
                saarthiMood = CompanionMood.WELCOMING,
                saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.READY, mode),
                availableStorageBytes = queryAvailableStorageBytes()
            )
        }
    }

    fun toggleLens() {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.READY) return
        val caps = current.capabilities
        if (!caps.hasFrontCamera || !caps.hasBackCamera) return
        val nextLens = if (current.lens == CameraLensOption.FRONT) {
            CameraLensOption.BACK
        } else {
            CameraLensOption.FRONT
        }
        _uiState.update { it.copy(lens = nextLens) }
    }

    fun selectQuality(quality: VideoCaptureQuality) {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.READY) return
        if (current.capabilities.supportedQualities.isNotEmpty() &&
            quality !in current.capabilities.supportedQualities
        ) return
        _uiState.update { it.copy(quality = quality) }
    }

    fun onCapabilitiesChanged(capabilities: CameraCapabilities) {
        val noCamera = !capabilities.hasFrontCamera && !capabilities.hasBackCamera
        _uiState.update { state ->
            val resolvedLens = when {
                state.lens == CameraLensOption.FRONT && capabilities.hasFrontCamera -> CameraLensOption.FRONT
                state.lens == CameraLensOption.BACK && capabilities.hasBackCamera -> CameraLensOption.BACK
                capabilities.hasFrontCamera -> CameraLensOption.FRONT
                capabilities.hasBackCamera -> CameraLensOption.BACK
                else -> state.lens
            }
            val resolvedQuality = when {
                capabilities.supportedQualities.isEmpty() -> state.quality
                state.quality in capabilities.supportedQualities -> state.quality
                VideoCaptureQuality.HD_720P in capabilities.supportedQualities -> VideoCaptureQuality.HD_720P
                else -> capabilities.supportedQualities.first()
            }
            state.copy(
                capabilities = capabilities,
                lens = resolvedLens,
                quality = resolvedQuality,
                cameraUnavailableDetected = noCamera,
                saarthiMessage = if (noCamera && state.stage == ReflectionCaptureStage.READY && state.captureMode == CaptureMode.VIDEO) {
                    "No camera detected. You can switch to audio-only anytime."
                } else {
                    state.saarthiMessage
                }
            )
        }
    }

    fun updateTargetRotation(rotation: Int) {
        if (appContext != null) {
            videoController.updateTargetRotation(rotation)
        }
    }

    fun onCameraError(message: String) {
        val current = _uiState.value
        if (shouldIgnoreCameraBindErrorDuringCapture(current.stage, message)) {
            return
        }
        val noCameraHint = message.contains("No camera", ignoreCase = true)
        _errorMessage.value = message
        _uiState.update {
            it.copy(
                stage = ReflectionCaptureStage.ERROR,
                errorCode = CameraCaptureErrorCodes.CAMERA_ERROR,
                errorMessage = message,
                cameraUnavailableDetected = it.cameraUnavailableDetected || noCameraHint,
                saarthiMood = CompanionMood.ERROR,
                saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, it.captureMode, message)
            )
        }
    }

    fun showPermissionsSheet() {
        _uiState.update { it.copy(showPermissionsSheet = true) }
    }

    fun dismissPermissionsSheet() {
        _uiState.update { it.copy(showPermissionsSheet = false) }
    }

    fun onPermissionsUpdated(
        hasCamera: Boolean,
        hasMic: Boolean,
        cameraDeniedPermanently: Boolean = _uiState.value.isCameraDeniedPermanently,
        micDeniedPermanently: Boolean = _uiState.value.isMicDeniedPermanently
    ) {
        _uiState.update { state ->
            state.copy(
                isCameraDeniedPermanently = if (hasCamera) false else cameraDeniedPermanently,
                isMicDeniedPermanently = if (hasMic) false else micDeniedPermanently,
                showPermissionsSheet = if (hasCamera && hasMic) false else state.showPermissionsSheet,
                availableStorageBytes = queryAvailableStorageBytes()
            )
        }
    }

    fun startVideoCapture(includeAudio: Boolean = true): Boolean {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.READY &&
            current.stage != ReflectionCaptureStage.ERROR
        ) {
            return false
        }

        val freeBytes = queryAvailableStorageBytes()
        if (freeBytes in 0L until ReflectionCaptureDefaults.MIN_STORAGE_BYTES) {
            val msg = "At least 50 MB of free storage is required to record a video reflection."
            _errorMessage.value = msg
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.ERROR,
                    availableStorageBytes = freeBytes,
                    errorCode = CameraCaptureErrorCodes.INSUFFICIENT_STORAGE,
                    errorMessage = msg,
                    saarthiMood = CompanionMood.ERROR,
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.VIDEO, msg)
                )
            }
            return false
        }

        _errorMessage.value = null
        _uiState.update {
            it.copy(
                captureMode = CaptureMode.VIDEO,
                importSource = ImportSource.CAPTURED,
                sourceUri = null,
                durationMs = 0L,
                recordedBytes = 0L,
                audioAmplitude = 0f,
                hasAudibleSample = false,
                audioIssueMessage = null,
                waveformSamples = ReflectionCaptureDefaults.EMPTY_WAVEFORM,
                previewFilePath = null,
                validationResult = null,
                errorCode = null,
                errorMessage = null,
                limitReachedNote = null,
                availableStorageBytes = freeBytes
            )
        }

        val started = videoController.startRecording(
            userScope = cachedUserScope,
            includeAudio = includeAudio,
            maxDurationMs = ReflectionCaptureDefaults.MAX_DURATION_MS,
            maxFileSizeBytes = ReflectionCaptureDefaults.EFFECTIVE_CAMERA_MAX_BYTES,
            onTelemetry = { telemetry -> onVideoTelemetry(telemetry) },
            onStarted = {
                _uiState.update { state ->
                    if (state.stage == ReflectionCaptureStage.FINALIZING ||
                        state.stage == ReflectionCaptureStage.VALIDATING ||
                        state.stage == ReflectionCaptureStage.PREVIEW ||
                        state.stage == ReflectionCaptureStage.SAVING
                    ) {
                        state
                    } else {
                        state.copy(
                            stage = ReflectionCaptureStage.RECORDING,
                            saarthiMood = moodForStage(ReflectionCaptureStage.RECORDING),
                            saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.RECORDING, CaptureMode.VIDEO)
                        )
                    }
                }
            },
            onFinalized = { result -> handleVideoFinalized(result) }
        )

        if (started) {
            _uiState.update { state ->
                if (state.stage == ReflectionCaptureStage.ERROR) {
                    state
                } else {
                    state.copy(
                        stage = ReflectionCaptureStage.RECORDING,
                        saarthiMood = moodForStage(ReflectionCaptureStage.RECORDING),
                        saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.RECORDING, CaptureMode.VIDEO)
                    )
                }
            }
        }
        return started
    }

    private fun onVideoTelemetry(telemetry: CameraRecordingTelemetry) {
        val nextStage = if (telemetry.isPaused) {
            ReflectionCaptureStage.PAUSED
        } else {
            ReflectionCaptureStage.RECORDING
        }
        _uiState.update { state ->
            if (state.stage != ReflectionCaptureStage.RECORDING &&
                state.stage != ReflectionCaptureStage.PAUSED
            ) {
                state
            } else {
                val amp = if (telemetry.isPaused) 0f else telemetry.audioAmplitude.coerceIn(0f, 1f)
                val samples = if (telemetry.isPaused) {
                    state.waveformSamples
                } else {
                    appendWaveformSample(state.waveformSamples, amp)
                }
                val note = when {
                    isApproachingSizeLimit(telemetry.recordedBytes, state.maxFileSizeBytes) ->
                        "Approaching 50 MB upload limit — wrapping up soon."
                    telemetry.durationMs >= state.maxDurationMs - 30_000L ->
                        "30 seconds remaining in your 5-minute take."
                    else -> state.limitReachedNote
                }
                val audioWarning = when {
                    !telemetry.audioIssueMessage.isNullOrBlank() -> telemetry.audioIssueMessage
                    telemetry.durationMs >= 4_000L && !telemetry.hasAudibleSample ->
                        "No audible mic signal detected yet. Check headset/Bluetooth mic or speak closer."
                    else -> null
                }
                state.copy(
                    stage = nextStage,
                    durationMs = maxOf(state.durationMs, telemetry.durationMs),
                    recordedBytes = maxOf(state.recordedBytes, telemetry.recordedBytes),
                    audioAmplitude = amp,
                    hasAudibleSample = state.hasAudibleSample || telemetry.hasAudibleSample,
                    audioIssueMessage = audioWarning,
                    waveformSamples = samples,
                    saarthiMood = moodForStage(nextStage),
                    saarthiMessage = saarthiMessageFor(nextStage, CaptureMode.VIDEO),
                    limitReachedNote = note
                )
            }
        }
    }

    private fun handleVideoFinalized(result: CameraCaptureResult) {
        if (result.errorCode == CameraCaptureErrorCodes.CANCELLED) {
            _uiState.update { state ->
                if (state.savedRecordingId != null) state else resetToReadyState(state)
            }
            return
        }

        val finalizedPath = result.filePath
        if (result.isSuccess && !finalizedPath.isNullOrBlank()) {
            _audioPath.value = finalizedPath
            viewModelScope.launch {
                validateAndTransition(
                    filePath = finalizedPath,
                    isVideo = true,
                    capturedDurationMs = result.durationMs,
                    capturedBytes = result.fileSizeBytes
                )
            }
        } else {
            val next = transitionOnCaptureFinalize(_uiState.value, result)
            _errorMessage.value = next.errorMessage
            _uiState.value = next
        }
    }

    /** Starts microphone-only capture (fallback mode and compatibility entry point). */
    fun startCapture(): Boolean {
        val current = _uiState.value
        if (current.stage == ReflectionCaptureStage.RECORDING ||
            current.stage == ReflectionCaptureStage.FINALIZING ||
            current.stage == ReflectionCaptureStage.VALIDATING ||
            current.stage == ReflectionCaptureStage.SAVING
        ) {
            return false
        }
        return try {
            _errorMessage.value = null
            val path = audioRecorderManager.startRecording(recorderOwnerId)
            ownsActiveAudioRecording = true
            audioAccumulatedMs = 0L
            audioSegmentStartMs = System.currentTimeMillis()
            audioMaxSizeStopRequested = false
            _audioPath.value = path
            _uiState.update {
                it.copy(
                    captureMode = CaptureMode.AUDIO_FALLBACK,
                    stage = ReflectionCaptureStage.RECORDING,
                    durationMs = 0L,
                    recordedBytes = 0L,
                    audioAmplitude = 0f,
                    waveformSamples = ReflectionCaptureDefaults.EMPTY_WAVEFORM,
                    previewFilePath = null,
                    validationResult = null,
                    errorCode = null,
                    errorMessage = null,
                    limitReachedNote = null,
                    saarthiMood = moodForStage(ReflectionCaptureStage.RECORDING),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.RECORDING, CaptureMode.AUDIO_FALLBACK)
                )
            }
            startAudioTelemetryLoop(path)
            true
        } catch (e: Exception) {
            val msg = e.message ?: "Unable to start microphone recording."
            _errorMessage.value = msg
            _uiState.update {
                it.copy(
                    captureMode = CaptureMode.AUDIO_FALLBACK,
                    stage = ReflectionCaptureStage.ERROR,
                    errorCode = CameraCaptureErrorCodes.MIC_ERROR,
                    errorMessage = msg,
                    saarthiMood = CompanionMood.ERROR,
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.AUDIO_FALLBACK, msg)
                )
            }
            false
        }
    }

    private fun startAudioTelemetryLoop(path: String) {
        audioTelemetryJob?.cancel()
        audioTelemetryJob = viewModelScope.launch {
            var tick = 0
            while (_uiState.value.stage == ReflectionCaptureStage.RECORDING &&
                _uiState.value.captureMode == CaptureMode.AUDIO_FALLBACK
            ) {
                val nowMs = System.currentTimeMillis()
                val elapsedMs = (audioAccumulatedMs + (nowMs - audioSegmentStartMs)).coerceAtLeast(0L)
                val amp = getCurrentAmplitude()
                val bytes = if (tick % 5 == 0) {
                    runCatching { File(path).takeIf { it.exists() }?.length() ?: 0L }.getOrDefault(0L)
                } else {
                    _uiState.value.recordedBytes
                }
                tick += 1

                _uiState.update { state ->
                    if (state.stage != ReflectionCaptureStage.RECORDING ||
                        state.captureMode != CaptureMode.AUDIO_FALLBACK
                    ) {
                        state
                    } else {
                        state.copy(
                            durationMs = maxOf(state.durationMs, elapsedMs),
                            recordedBytes = maxOf(state.recordedBytes, bytes),
                            audioAmplitude = amp,
                            waveformSamples = appendWaveformSample(state.waveformSamples, amp)
                        )
                    }
                }

                val stateSnapshot = _uiState.value
                if (!audioMaxSizeStopRequested &&
                    (elapsedMs >= stateSnapshot.maxDurationMs ||
                        bytes >= ReflectionCaptureDefaults.EFFECTIVE_CAMERA_MAX_BYTES)
                ) {
                    audioMaxSizeStopRequested = true
                    stopCapture()
                    break
                }
                delay(95L)
            }
        }
    }

    fun pauseCapture() {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.RECORDING) return

        if (current.captureMode == CaptureMode.VIDEO && appContext != null) {
            if (videoController.pauseRecording()) {
                _uiState.update {
                    it.copy(
                        stage = ReflectionCaptureStage.PAUSED,
                        audioAmplitude = 0f,
                        saarthiMood = moodForStage(ReflectionCaptureStage.PAUSED),
                        saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.PAUSED, CaptureMode.VIDEO)
                    )
                }
            }
        } else {
            audioTelemetryJob?.cancel()
            audioTelemetryJob = null
            audioAccumulatedMs += (System.currentTimeMillis() - audioSegmentStartMs).coerceAtLeast(0L)
            audioRecorderManager.pauseRecording(recorderOwnerId)
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.PAUSED,
                    durationMs = maxOf(it.durationMs, audioAccumulatedMs),
                    audioAmplitude = 0f,
                    saarthiMood = moodForStage(ReflectionCaptureStage.PAUSED),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.PAUSED, CaptureMode.AUDIO_FALLBACK)
                )
            }
        }
    }

    fun resumeCapture() {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.PAUSED) return

        if (current.captureMode == CaptureMode.VIDEO && appContext != null) {
            if (videoController.resumeRecording()) {
                _uiState.update {
                    it.copy(
                        stage = ReflectionCaptureStage.RECORDING,
                        saarthiMood = moodForStage(ReflectionCaptureStage.RECORDING),
                        saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.RECORDING, CaptureMode.VIDEO)
                    )
                }
            }
        } else {
            audioRecorderManager.resumeRecording(recorderOwnerId)
            audioSegmentStartMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.RECORDING,
                    saarthiMood = moodForStage(ReflectionCaptureStage.RECORDING),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.RECORDING, CaptureMode.AUDIO_FALLBACK)
                )
            }
            val currentPath = _audioPath.value
            if (currentPath.isNotBlank()) {
                startAudioTelemetryLoop(currentPath)
            }
        }
    }

    fun stopCapture() {
        val current = _uiState.value
        if (current.captureMode == CaptureMode.VIDEO && appContext != null) {
            if (current.stage != ReflectionCaptureStage.RECORDING &&
                current.stage != ReflectionCaptureStage.PAUSED
            ) return
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.FINALIZING,
                    audioAmplitude = 0f,
                    saarthiMood = moodForStage(ReflectionCaptureStage.FINALIZING),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.FINALIZING, CaptureMode.VIDEO)
                )
            }
            if (!videoController.stopRecording()) {
                val msg = "Unable to stop the active video recording. Please try again."
                _errorMessage.value = msg
                _uiState.update {
                    it.copy(
                        stage = ReflectionCaptureStage.ERROR,
                        errorCode = CameraCaptureErrorCodes.CAMERA_ERROR,
                        errorMessage = msg,
                        saarthiMood = CompanionMood.ERROR,
                        saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.VIDEO, msg)
                    )
                }
            }
            return
        }

        // Audio fallback / compatibility stop path
        audioTelemetryJob?.cancel()
        audioTelemetryJob = null
        if (current.stage == ReflectionCaptureStage.RECORDING) {
            audioAccumulatedMs += (System.currentTimeMillis() - audioSegmentStartMs).coerceAtLeast(0L)
        }
        val path = audioRecorderManager.stopRecording(recorderOwnerId)
        ownsActiveAudioRecording = false
        if (path.isNotBlank()) {
            _audioPath.value = path
        }

        val hasValidator = validateMediaAction != null || mediaValidator != null
        if (!hasValidator) {
            _uiState.update {
                it.copy(
                    previewFilePath = path.takeIf { p -> p.isNotBlank() },
                    durationMs = maxOf(it.durationMs, audioAccumulatedMs),
                    audioAmplitude = 0f,
                    stage = if (path.isNotBlank()) ReflectionCaptureStage.PREVIEW else ReflectionCaptureStage.READY,
                    saarthiMood = if (path.isNotBlank()) CompanionMood.ENCOURAGING else CompanionMood.WELCOMING,
                    saarthiMessage = saarthiMessageFor(
                        if (path.isNotBlank()) ReflectionCaptureStage.PREVIEW else ReflectionCaptureStage.READY,
                        CaptureMode.AUDIO_FALLBACK
                    )
                )
            }
            return
        }

        if (path.isBlank()) {
            val msg = "No audio data was captured. Please try recording again."
            _errorMessage.value = msg
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.ERROR,
                    errorCode = CameraCaptureErrorCodes.NO_VALID_DATA,
                    errorMessage = msg,
                    saarthiMood = CompanionMood.ERROR,
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.AUDIO_FALLBACK, msg)
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                stage = ReflectionCaptureStage.FINALIZING,
                durationMs = maxOf(it.durationMs, audioAccumulatedMs),
                audioAmplitude = 0f,
                saarthiMood = moodForStage(ReflectionCaptureStage.FINALIZING),
                saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.FINALIZING, CaptureMode.AUDIO_FALLBACK)
            )
        }
        viewModelScope.launch {
            validateAndTransition(
                filePath = path,
                isVideo = false,
                capturedDurationMs = maxOf(_uiState.value.durationMs, audioAccumulatedMs),
                capturedBytes = runCatching { File(path).length() }.getOrDefault(0L)
            )
        }
    }

    internal suspend fun validateAndTransition(
        filePath: String,
        isVideo: Boolean,
        capturedDurationMs: Long,
        capturedBytes: Long
    ) {
        _uiState.update {
            it.copy(
                stage = ReflectionCaptureStage.VALIDATING,
                durationMs = maxOf(it.durationMs, capturedDurationMs),
                recordedBytes = maxOf(it.recordedBytes, capturedBytes),
                audioAmplitude = 0f,
                saarthiMood = moodForStage(ReflectionCaptureStage.VALIDATING),
                saarthiMessage = saarthiMessageFor(
                    ReflectionCaptureStage.VALIDATING,
                    if (isVideo) CaptureMode.VIDEO else CaptureMode.AUDIO_FALLBACK
                )
            )
        }

        val customValidator = validateMediaAction
        val result = withContext(ioDispatcher) {
            val file = File(filePath)
            when {
                customValidator != null -> customValidator.invoke(file, isVideo)
                mediaValidator != null -> if (isVideo) {
                    mediaValidator.validateVideo(file, requireAudioTrack = true)
                } else {
                    mediaValidator.validateAudio(file)
                }
                else -> MediaValidationResult(
                    isValid = file.exists() && file.length() > 0L,
                    mimeType = if (isVideo) Recording.DEFAULT_VIDEO_MIME_TYPE else Recording.DEFAULT_AUDIO_MIME_TYPE,
                    fileSizeBytes = file.length(),
                    durationSeconds = (capturedDurationMs / 1000L).toInt().coerceAtLeast(1),
                    hasAudioTrack = true,
                    hasVideoTrack = isVideo
                )
            }
        }

        if (!result.isValid) {
            deleteUncommittedFileSafely(filePath, isVideo)
            _audioPath.value = ""
        }

        val next = transitionOnValidationResult(_uiState.value, filePath, result)
        _errorMessage.value = next.errorMessage
        _uiState.value = next
    }

    fun retake() {
        val current = _uiState.value
        if (current.stage == ReflectionCaptureStage.SAVING) return
        cleanupUncommittedCapture(current)
        _audioPath.value = ""
        _errorMessage.value = null
        _uiState.update { resetToReadyState(it) }
    }

    fun requestDiscard(
        leaveOnConfirm: Boolean = false,
        onDiscardImmediately: (() -> Unit)? = null
    ) {
        val current = _uiState.value
        if (current.stage == ReflectionCaptureStage.SAVING) return
        if (current.stage == ReflectionCaptureStage.READY && current.previewFilePath.isNullOrBlank()) {
            onDiscardImmediately?.invoke()
            return
        }
        _uiState.update {
            it.copy(
                showDiscardConfirm = true,
                leaveOnDiscardConfirm = leaveOnConfirm
            )
        }
    }

    fun dismissDiscard() {
        _uiState.update {
            it.copy(
                showDiscardConfirm = false,
                leaveOnDiscardConfirm = false
            )
        }
    }

    fun confirmDiscard(onDiscarded: () -> Unit = {}) {
        val current = _uiState.value
        _uiState.update {
            it.copy(
                showDiscardConfirm = false,
                leaveOnDiscardConfirm = false
            )
        }
        if (current.stage == ReflectionCaptureStage.SAVING) return
        cleanupUncommittedCapture(current)
        _audioPath.value = ""
        _errorMessage.value = null
        _uiState.update { resetToReadyState(it) }
        onDiscarded()
    }

    fun cancelCapture() {
        val current = _uiState.value
        audioTelemetryJob?.cancel()
        audioTelemetryJob = null
        if (ownsActiveAudioRecording) {
            audioRecorderManager.cancelRecording(recorderOwnerId)
            ownsActiveAudioRecording = false
        } else {
            audioRecorderManager.cancelRecording(recorderOwnerId)
        }
        if (appContext != null && current.captureMode == CaptureMode.VIDEO && savedRecordingIdRef.get() == null) {
            videoController.cancelAndDelete()
        }
        current.previewFilePath?.let { path ->
            deleteUncommittedFileSafely(path, current.captureMode == CaptureMode.VIDEO)
        }
        _audioPath.value = ""
        _errorMessage.value = null
        _uiState.update { resetToReadyState(it) }
    }

    fun dismissError() {
        val current = _uiState.value
        if (current.stage != ReflectionCaptureStage.ERROR) return
        _errorMessage.value = null
        if (!current.previewFilePath.isNullOrBlank() && current.validationResult?.isValid == true) {
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.PREVIEW,
                    errorCode = null,
                    errorMessage = null,
                    saarthiMood = moodForStage(ReflectionCaptureStage.PREVIEW),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.PREVIEW, it.captureMode)
                )
            }
        } else {
            _uiState.update { resetToReadyState(it) }
        }
    }

    fun onPreviewPlaybackError(message: String) {
        _errorMessage.value = message
        _uiState.update {
            it.copy(
                errorCode = "PLAYBACK_ERROR",
                errorMessage = "Preview playback had an issue: $message You can still retake or discard.",
                saarthiMood = CompanionMood.ERROR
            )
        }
    }

    fun saveAndSubmit(onSaved: (String) -> Unit) {
        val current = _uiState.value
        val previewPath = current.previewFilePath
        val validation = current.validationResult
        if (!canSave(current, savingGuard.get()) || previewPath.isNullOrBlank() || validation == null) {
            return
        }
        if (!savingGuard.compareAndSet(false, true)) {
            return
        }

        _errorMessage.value = null
        _uiState.update {
            it.copy(
                stage = ReflectionCaptureStage.SAVING,
                errorCode = null,
                errorMessage = null,
                saarthiMood = moodForStage(ReflectionCaptureStage.SAVING),
                saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.SAVING, it.captureMode)
            )
        }

        viewModelScope.launch {
            try {
                val activeUserScope = currentUserScope()
                val now = nowProvider()
                val id = UUID.randomUUID().toString()
                val isVideo = current.captureMode == CaptureMode.VIDEO && validation.hasVideoTrack
                val recording = buildRecordingToSave(
                    id = id,
                    userScope = activeUserScope,
                    prompt = current.prompt.ifBlank { getCurrentPrompt() },
                    promptCategory = current.promptCategory.ifBlank { getCurrentCategory() },
                    filePath = previewPath,
                    isVideo = isVideo,
                    validation = validation,
                    now = now,
                    importSource = current.importSource,
                    sourceUri = current.sourceUri
                )

                // Room is source of truth — persist before triggering export or upload.
                recordingRepository.save(recording)

                // Mark saved BEFORE launching background jobs so onCleared() never deletes the file.
                savedFilePath = recording.audioPath
                savedRecordingIdRef.set(recording.id)
                _uiState.update { it.copy(savedRecordingId = recording.id) }

                runCatching { updateProfileStats(recording, now) }

                // Export only newly captured camera videos; imported Gallery videos already exist on device.
                if (recording.isVideo && recording.importSource == ImportSource.CAPTURED.name) {
                    launchIndependentVideoExport(recording.id)
                }
                runCatching { enqueueUpload(recording.id) }

                onSaved(recording.id)
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to save this reflection on device. Please try again."
                _errorMessage.value = msg
                _uiState.update {
                    it.copy(
                        stage = ReflectionCaptureStage.ERROR,
                        errorCode = "SAVE_ERROR",
                        errorMessage = msg,
                        saarthiMood = CompanionMood.ERROR,
                        saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, it.captureMode, msg)
                    )
                }
            } finally {
                savingGuard.set(false)
            }
        }
    }

    /** Reads live microphone amplitude normalized gently to 0f..1f for calm reactive feedback. */
    fun getCurrentAmplitude(): Float {
        val raw = audioRecorderManager.getMaxAmplitude(recorderOwnerId)
        if (raw <= 0) return 0f
        val db = 20.0 * log10(raw.toDouble())
        return ((db - 40.0) / 50.0).toFloat().coerceIn(0f, 1f)
    }

    fun saveCapturedRecording(durationSeconds: Int, onSaved: (String) -> Unit) {
        if (!savingGuard.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val id = UUID.randomUUID().toString()
                val now = nowProvider()
                val activeUserScope = currentUserScope()
                val path = _audioPath.value
                val recording = Recording(
                    id = id,
                    userScope = activeUserScope,
                    syncStatus = SyncStatus.LOCAL_CAPTURED,
                    processingState = ProcessingState.NOT_SUBMITTED.name,
                    mediaValidationState = MediaValidationState.SAVED_PRIVATE.name,
                    publicExportState = PublicExportState.NOT_APPLICABLE.name,
                    mimeType = Recording.DEFAULT_AUDIO_MIME_TYPE,
                    fileSizeBytes = runCatching { File(path).length() }.getOrDefault(0L),
                    isVideo = false,
                    hasAudioTrack = true,
                    hasVideoTrack = false,
                    prompt = getCurrentPrompt(),
                    promptCategory = getCurrentCategory().lowercase(Locale.US),
                    audioPath = path,
                    durationSeconds = durationSeconds,
                    feedback = "",
                    createdAt = now,
                    updatedAt = now
                )
                recordingRepository.save(recording)
                savedFilePath = recording.audioPath
                savedRecordingIdRef.set(recording.id)
                _uiState.update { it.copy(savedRecordingId = recording.id) }
                runCatching { updateProfileStats(recording, now) }
                runCatching { enqueueUpload(id) }
                onSaved(id)
            } finally {
                savingGuard.set(false)
            }
        }
    }

    suspend fun saveRecording(recording: Recording) {
        recordingRepository.save(recording)
        updateProfileStats(recording, nowProvider())
    }

    private suspend fun updateProfileStats(latestRecording: Recording, now: Date) {
        val profile = userProfileRepository.getCurrent().firstOrNull() ?: return
        val all = runCatching { recordingRepository.getAllForScope(latestRecording.userScope).firstOrNull() }.getOrNull()
            ?: listOf(latestRecording)
        val streak = StreakCalculator.compute(all)
        val updated = profile.copy(
            totalRecordings = all.size,
            totalDurationSeconds = all.sumOf { it.durationSeconds.toLong() },
            currentStreak = streak.currentStreak,
            longestStreak = maxOf(profile.longestStreak, streak.longestStreak),
            lastRecordingDate = now,
            updatedAt = now
        )
        userProfileRepository.save(updated)
    }

    private suspend fun currentUserScope(): String {
        val session = runCatching { authSessionProvider?.sessionState?.firstOrNull() }.getOrNull()
        val id = session?.userId?.takeIf { it.isNotBlank() }
        if (id != null) {
            cachedUserScope = id
            return id
        }
        return cachedUserScope.ifBlank { Recording.LOCAL_SCOPE }
    }

    private fun launchIndependentVideoExport(recordingId: String) {
        val customAction = videoExportAction
        val manager = mediaExportManager
        if (customAction == null && manager == null) return
        exportScope.launch {
            runCatching {
                if (customAction != null) {
                    customAction.invoke(recordingId)
                } else {
                    manager?.exportVideoRecording(recordingId)
                }
            }
        }
    }

    private fun enqueueUpload(recordingId: String) {
        val customEnqueue = enqueueSyncAction
        if (customEnqueue != null) {
            customEnqueue.invoke(recordingId)
        } else {
            recordingSyncRepository.enqueueUploadAndSync(recordingId)
        }
    }

    private fun cleanupUncommittedCapture(state: RecordingUiState) {
        audioTelemetryJob?.cancel()
        audioTelemetryJob = null
        if (ownsActiveAudioRecording) {
            audioRecorderManager.cancelRecording(recorderOwnerId)
            ownsActiveAudioRecording = false
        }
        if (appContext != null && state.captureMode == CaptureMode.VIDEO && savedRecordingIdRef.get() == null) {
            videoController.cancelAndDelete()
        }
        state.previewFilePath?.let { path ->
            deleteUncommittedFileSafely(path, state.captureMode == CaptureMode.VIDEO)
        }
    }

    private fun deleteUncommittedFileSafely(filePath: String?, isVideo: Boolean): Boolean {
        if (filePath.isNullOrBlank()) return false
        if (savedRecordingIdRef.get() != null || filePath == savedFilePath) return false
        val customDelete = deleteFileAction
        if (customDelete != null) {
            return runCatching { customDelete.invoke(filePath) }.getOrDefault(false)
        }
        val ctx = appContext ?: return false
        return if (isVideo) {
            videoController.deleteRecordingFile(filePath)
        } else {
            runCatching {
                val root = File(ctx.filesDir, ReflectionVideoCaptureController.RECORDINGS_ROOT_DIR).canonicalFile
                val target = File(filePath).canonicalFile
                if (target.path.startsWith(root.path + File.separator) && target.exists()) {
                    target.delete()
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    /**
     * Imports an existing video selected via Android Photo Picker into private app storage,
     * validates container/streams/PCM audio signal, and opens the preview stage.
     */
    fun importVideoFromUri(uri: Uri) {
        val ctx = appContext ?: return
        val current = _uiState.value
        if (current.stage == ReflectionCaptureStage.RECORDING ||
            current.stage == ReflectionCaptureStage.FINALIZING ||
            current.stage == ReflectionCaptureStage.VALIDATING ||
            current.stage == ReflectionCaptureStage.SAVING
        ) return

        val freeBytes = queryAvailableStorageBytes()
        if (freeBytes in 0L until ReflectionCaptureDefaults.MIN_STORAGE_BYTES) {
            val msg = "At least 50 MB of free storage is required to import this video."
            _errorMessage.value = msg
            _uiState.update {
                it.copy(
                    stage = ReflectionCaptureStage.ERROR,
                    errorCode = CameraCaptureErrorCodes.INSUFFICIENT_STORAGE,
                    errorMessage = msg,
                    saarthiMood = CompanionMood.ERROR,
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.VIDEO, msg)
                )
            }
            return
        }

        _errorMessage.value = null
        _uiState.update {
            it.copy(
                captureMode = CaptureMode.VIDEO,
                importSource = ImportSource.IMPORTED_PICKER,
                sourceUri = uri.toString(),
                stage = ReflectionCaptureStage.VALIDATING,
                durationMs = 0L,
                recordedBytes = 0L,
                audioAmplitude = 0f,
                hasAudibleSample = false,
                audioIssueMessage = null,
                errorCode = null,
                errorMessage = null,
                saarthiMood = CompanionMood.THINKING,
                saarthiMessage = "Checking your selected video…"
            )
        }

        viewModelScope.launch {
            val copyResult = withContext(ioDispatcher) {
                runCatching {
                    val mime = ctx.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
                    if (mime.isNotBlank() && !mime.startsWith("video/")) {
                        throw IllegalArgumentException("Please select a video file (MP4 recommended).")
                    }
                    val scopeDirName = cachedUserScope.ifBlank { Recording.LOCAL_SCOPE }
                        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    val dir = File(
                        File(ctx.filesDir, ReflectionVideoCaptureController.RECORDINGS_ROOT_DIR),
                        scopeDirName
                    )
                    if (!dir.exists()) dir.mkdirs()
                    val destFile = File(dir, "import_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.mp4")
                    val input = ctx.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open the selected video.")
                    input.use { src ->
                        destFile.outputStream().use { dst ->
                            val buf = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val read = src.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > ReflectionCaptureDefaults.MAX_FILE_SIZE_BYTES) {
                                    dst.close()
                                    destFile.delete()
                                    throw IllegalArgumentException("Selected video exceeds the 50 MB upload limit.")
                                }
                                dst.write(buf, 0, read)
                            }
                            if (total <= 0L) {
                                destFile.delete()
                                throw IllegalArgumentException("Selected video file is empty.")
                            }
                        }
                    }
                    destFile
                }
            }

            copyResult.onSuccess { destFile ->
                _audioPath.value = destFile.absolutePath
                validateAndTransition(
                    filePath = destFile.absolutePath,
                    isVideo = true,
                    capturedDurationMs = 0L,
                    capturedBytes = destFile.length()
                )
            }.onFailure { err ->
                val msg = err.message ?: "Could not import the selected video."
                _errorMessage.value = msg
                _uiState.update {
                    it.copy(
                        stage = ReflectionCaptureStage.ERROR,
                        importSource = ImportSource.CAPTURED,
                        sourceUri = null,
                        errorCode = MediaValidator.ERROR_INVALID_CONTAINER,
                        errorMessage = msg,
                        saarthiMood = CompanionMood.ERROR,
                        saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.VIDEO, msg)
                    )
                }
            }
        }
    }

    private fun resetToReadyState(state: RecordingUiState): RecordingUiState {
        return state.copy(
            stage = ReflectionCaptureStage.READY,
            importSource = ImportSource.CAPTURED,
            sourceUri = null,
            durationMs = 0L,
            recordedBytes = 0L,
            audioAmplitude = 0f,
            hasAudibleSample = false,
            audioIssueMessage = null,
            waveformSamples = ReflectionCaptureDefaults.EMPTY_WAVEFORM,
            previewFilePath = null,
            validationResult = null,
            errorCode = null,
            errorMessage = null,
            showDiscardConfirm = false,
            leaveOnDiscardConfirm = false,
            limitReachedNote = null,
            availableStorageBytes = queryAvailableStorageBytes(),
            saarthiMood = moodForStage(ReflectionCaptureStage.READY),
            saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.READY, state.captureMode)
        )
    }

    private fun queryAvailableStorageBytes(): Long {
        val customProvider = availableStorageProvider
        if (customProvider != null) {
            return runCatching { customProvider.invoke() }.getOrDefault(-1L)
        }
        val ctx = appContext ?: return -1L
        return ReflectionVideoCaptureController.availableStorageBytes(ctx)
    }

    override fun onCleared() {
        super.onCleared()
        audioTelemetryJob?.cancel()
        audioTelemetryJob = null
        audioRecorderManager.stopRecording(recorderOwnerId)
        ownsActiveAudioRecording = false

        // Never delete a recording that has already been persisted to Room.
        if (savedRecordingIdRef.get() == null) {
            val current = _uiState.value
            if (appContext != null &&
                (videoController.isRecording || videoController.isFinalizing || videoController.currentOutputFile != null)
            ) {
                videoController.cancelAndDelete()
            }
            current.previewFilePath?.let { path ->
                deleteUncommittedFileSafely(path, current.captureMode == CaptureMode.VIDEO)
            }
        }
    }

    private fun buildPersonalizedPrompts(topics: List<String>, goal: String): List<String> {
        val extras = buildList {
            if (topics.any { it.contains("HR", ignoreCase = true) || it.contains("interview", ignoreCase = true) } ||
                goal.contains("interview", ignoreCase = true)
            ) {
                add("Walk me through a project decision you would handle differently today")
                add("Tell me about a time you turned ambiguous feedback into clear progress")
            }
            if (topics.any { it.contains("technical", ignoreCase = true) || it.contains("course", ignoreCase = true) }) {
                add("Explain one complex concept from your field in under 60 seconds")
            }
            if (topics.any { it.contains("elevator", ignoreCase = true) || it.contains("demo", ignoreCase = true) }) {
                add("Give a concise 45-second pitch introducing yourself and what you build")
            }
            if (topics.any { it.contains("daily", ignoreCase = true) || it.contains("story", ignoreCase = true) }) {
                add("Share one small moment from today that shifted your perspective")
            }
        }
        return (extras + getDefaultPrompts()).distinct()
    }

    private fun getDefaultPrompts(): List<String> {
        return listOf(
            "Describe a challenge you overcame recently",
            "Explain a project you're proud of",
            "What's your biggest professional goal?",
            "Tell me about a time you failed and what you learned",
            "How would you introduce yourself to a new team?",
            "What's a skill you're currently improving?",
            "Describe your ideal work environment",
            "What's the best feedback you've ever received?"
        )
    }

    private fun classifyCategory(prompt: String): String {
        val p = prompt.lowercase(Locale.US)
        return when {
            "interview" in p || "team" in p || "role" in p -> "Interview"
            "project" in p || "explain" in p || "demo" in p || "concept" in p || "pitch" in p -> "Clarity"
            "challenge" in p || "failed" in p || "story" in p || "moment" in p -> "Storytelling"
            "goal" in p || "feedback" in p || "skill" in p -> "Growth"
            else -> "Reflection"
        }
    }

    companion object {
        // Independent scope so gallery export continues even if user navigates off RecordingScreen right after save.
        private val exportScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun moodForStage(stage: ReflectionCaptureStage): CompanionMood = when (stage) {
            ReflectionCaptureStage.READY -> CompanionMood.WELCOMING
            ReflectionCaptureStage.RECORDING -> CompanionMood.LISTENING
            ReflectionCaptureStage.PAUSED -> CompanionMood.PAUSED
            ReflectionCaptureStage.FINALIZING -> CompanionMood.THINKING
            ReflectionCaptureStage.VALIDATING -> CompanionMood.THINKING
            ReflectionCaptureStage.PREVIEW -> CompanionMood.ENCOURAGING
            ReflectionCaptureStage.SAVING -> CompanionMood.THINKING
            ReflectionCaptureStage.ERROR -> CompanionMood.ERROR
        }

        fun saarthiMessageFor(
            stage: ReflectionCaptureStage,
            captureMode: CaptureMode,
            errorMessage: String? = null
        ): String = when (stage) {
            ReflectionCaptureStage.READY -> if (captureMode == CaptureMode.VIDEO) {
                "Take a breath. Look near the lens and speak naturally."
            } else {
                "Audio-only mode is ready. Speak clearly whenever you are."
            }
            ReflectionCaptureStage.RECORDING -> "Saarthi is listening calmly."
            ReflectionCaptureStage.PAUSED -> "Paused — resume whenever you feel ready."
            ReflectionCaptureStage.FINALIZING -> if (captureMode == CaptureMode.VIDEO) {
                "Finalizing video…"
            } else {
                "Finalizing audio…"
            }
            ReflectionCaptureStage.VALIDATING -> "Checking audio & video sync…"
            ReflectionCaptureStage.PREVIEW -> "Nice take! Review your reflection before saving."
            ReflectionCaptureStage.SAVING -> "Saving privately & preparing analysis…"
            ReflectionCaptureStage.ERROR -> errorMessage?.takeIf { it.isNotBlank() }
                ?: "Something interrupted this take. Let's try again."
        }

        fun buildRecordingToSave(
            id: String,
            userScope: String,
            prompt: String,
            promptCategory: String,
            filePath: String,
            isVideo: Boolean,
            validation: MediaValidationResult,
            now: Date,
            importSource: ImportSource = ImportSource.CAPTURED,
            sourceUri: String? = null
        ): Recording {
            val resolvedMime = if (isVideo) {
                validation.mimeType.ifBlank { Recording.DEFAULT_VIDEO_MIME_TYPE }
            } else {
                validation.mimeType.ifBlank { Recording.DEFAULT_AUDIO_MIME_TYPE }
            }
            val shouldExportPublic = isVideo && importSource == ImportSource.CAPTURED
            return Recording(
                id = id,
                userScope = userScope.ifBlank { Recording.LOCAL_SCOPE },
                syncStatus = SyncStatus.LOCAL_CAPTURED,
                processingState = ProcessingState.NOT_SUBMITTED.name,
                mediaValidationState = MediaValidationState.SAVED_PRIVATE.name,
                publicExportState = if (shouldExportPublic) {
                    PublicExportState.NOT_STARTED.name
                } else {
                    PublicExportState.NOT_APPLICABLE.name
                },
                publicExportFileName = if (shouldExportPublic) {
                    MediaExportManager.buildExportFileName(id, now)
                } else {
                    null
                },
                mimeType = resolvedMime,
                fileSizeBytes = validation.fileSizeBytes,
                durationSeconds = validation.durationSeconds,
                isVideo = isVideo,
                videoWidth = if (isVideo) validation.width else null,
                videoHeight = if (isVideo) validation.height else null,
                hasAudioTrack = validation.hasAudioTrack,
                hasVideoTrack = if (isVideo) validation.hasVideoTrack else false,
                importSource = importSource.name,
                sourceUri = sourceUri,
                videoCodec = if (isVideo) validation.videoCodec else null,
                audioCodec = validation.audioCodec,
                frameRate = if (isVideo) validation.frameRate else null,
                audioSampleRateHz = validation.audioSampleRateHz,
                audioChannelCount = validation.audioChannelCount,
                audioPeakDbfs = validation.audioPeakDbfs,
                audioRmsDbfs = validation.audioRmsDbfs,
                audioSignalStatus = validation.audioSignalStatus.name,
                mediaVerifiedAt = validation.verifiedAtMs,
                prompt = prompt,
                promptCategory = promptCategory.lowercase(Locale.US),
                audioPath = filePath,
                feedback = "",
                createdAt = now,
                updatedAt = now
            )
        }

        fun transitionOnValidationResult(
            state: RecordingUiState,
            filePath: String,
            result: MediaValidationResult
        ): RecordingUiState {
            return if (result.isValid) {
                val silentWarning = when (result.audioSignalStatus) {
                    AudioSignalStatus.SILENT_OR_NOISE_FLOOR ->
                        "Little or no audible speech was detected (${result.audioRmsDbfs?.let { String.format(Locale.US, "%.1f dBFS", it) } ?: "noise floor"}). Check your microphone before submitting."
                    AudioSignalStatus.NO_AUDIO_TRACK ->
                        "No audio track found in this video."
                    AudioSignalStatus.LOW_LEVEL ->
                        "Audio level is very quiet (${result.audioRmsDbfs?.let { String.format(Locale.US, "%.1f dBFS", it) } ?: "low"}). You can still submit or retake closer to the mic."
                    else -> null
                }
                state.copy(
                    stage = ReflectionCaptureStage.PREVIEW,
                    previewFilePath = filePath,
                    validationResult = result,
                    durationMs = maxOf(state.durationMs, result.durationSeconds * 1000L),
                    recordedBytes = result.fileSizeBytes,
                    audioAmplitude = 0f,
                    audioIssueMessage = silentWarning,
                    errorCode = null,
                    errorMessage = null,
                    saarthiMood = if (result.audioSignalStatus == AudioSignalStatus.SILENT_OR_NOISE_FLOOR) {
                        CompanionMood.EMPATHETIC
                    } else {
                        moodForStage(ReflectionCaptureStage.PREVIEW)
                    },
                    saarthiMessage = if (result.audioSignalStatus == AudioSignalStatus.SILENT_OR_NOISE_FLOOR) {
                        "I couldn't hear clear audio in this clip. Retake or check your mic."
                    } else {
                        saarthiMessageFor(ReflectionCaptureStage.PREVIEW, state.captureMode)
                    }
                )
            } else {
                val message = result.errorMessage
                    ?: "The captured file could not be verified. Please try recording again."
                state.copy(
                    stage = ReflectionCaptureStage.ERROR,
                    previewFilePath = null,
                    validationResult = result,
                    audioAmplitude = 0f,
                    errorCode = result.errorCode ?: MediaValidator.ERROR_INVALID_CONTAINER,
                    errorMessage = message,
                    saarthiMood = moodForStage(ReflectionCaptureStage.ERROR),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, state.captureMode, message)
                )
            }
        }

        fun transitionOnCaptureFinalize(
            state: RecordingUiState,
            result: CameraCaptureResult
        ): RecordingUiState {
            if (result.errorCode == CameraCaptureErrorCodes.CANCELLED) {
                return state.copy(
                    stage = ReflectionCaptureStage.READY,
                    durationMs = 0L,
                    recordedBytes = 0L,
                    audioAmplitude = 0f,
                    previewFilePath = null,
                    errorCode = null,
                    errorMessage = null,
                    saarthiMood = moodForStage(ReflectionCaptureStage.READY),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.READY, state.captureMode)
                )
            }
            if (result.isSuccess && !result.filePath.isNullOrBlank()) {
                return state.copy(
                    stage = ReflectionCaptureStage.VALIDATING,
                    durationMs = maxOf(state.durationMs, result.durationMs),
                    recordedBytes = result.fileSizeBytes,
                    audioAmplitude = 0f,
                    saarthiMood = moodForStage(ReflectionCaptureStage.VALIDATING),
                    saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.VALIDATING, CaptureMode.VIDEO)
                )
            }
            val msg = result.errorMessage ?: "Video recording failed. Please try again."
            return state.copy(
                stage = ReflectionCaptureStage.ERROR,
                audioAmplitude = 0f,
                errorCode = result.errorCode ?: CameraCaptureErrorCodes.CAMERA_ERROR,
                errorMessage = msg,
                saarthiMood = moodForStage(ReflectionCaptureStage.ERROR),
                saarthiMessage = saarthiMessageFor(ReflectionCaptureStage.ERROR, CaptureMode.VIDEO, msg)
            )
        }

        fun canSave(state: RecordingUiState, saveInFlight: Boolean): Boolean =
            !saveInFlight &&
                state.stage == ReflectionCaptureStage.PREVIEW &&
                !state.previewFilePath.isNullOrBlank() &&
                state.validationResult?.isValid == true

        fun shouldIgnoreCameraBindErrorDuringCapture(
            stage: ReflectionCaptureStage,
            message: String
        ): Boolean {
            if (stage == ReflectionCaptureStage.RECORDING ||
                stage == ReflectionCaptureStage.PAUSED ||
                stage == ReflectionCaptureStage.FINALIZING ||
                stage == ReflectionCaptureStage.VALIDATING ||
                stage == ReflectionCaptureStage.PREVIEW ||
                stage == ReflectionCaptureStage.SAVING
            ) {
                return true
            }
            return message.contains("before changing camera settings", ignoreCase = true)
        }

        fun isApproachingSizeLimit(recordedBytes: Long, maxFileSizeBytes: Long): Boolean =
            maxFileSizeBytes > 0L && recordedBytes >= (maxFileSizeBytes * 0.8f).toLong()

        fun appendWaveformSample(samples: List<Float>, nextAmplitude: Float): List<Float> {
            val clamped = nextAmplitude.coerceIn(0f, 1f)
            return if (samples.size <= 1) listOf(clamped) else samples.drop(1) + clamped
        }

        fun formatDurationMs(durationMs: Long): String {
            val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
            val mins = totalSeconds / 60L
            val secs = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }

        fun formatMegabytes(bytes: Long): String {
            val mb = (bytes.coerceAtLeast(0L)).toDouble() / (1024.0 * 1024.0)
            return String.format(Locale.US, "%.1f", mb)
        }
    }
}
