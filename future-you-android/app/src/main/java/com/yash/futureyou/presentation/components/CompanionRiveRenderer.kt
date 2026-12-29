package com.yash.futureyou.presentation.components

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.rive.Artboard
import app.rive.Fit
import app.rive.Rive
import app.rive.RiveFile
import app.rive.RiveFileSource
import app.rive.RiveLog
import app.rive.RivePointerInputMode
import app.rive.Result
import app.rive.StateMachine
import app.rive.ViewModelInstance
import app.rive.ViewModelSource
import app.rive.rememberRiveFile
import app.rive.rememberRiveWorkerOrNull
import app.rive.runtime.kotlin.core.Rive as RiveCore
import app.rive.runtime.kotlin.core.ViewModel
import com.yash.futureyou.BuildConfig
import kotlinx.coroutines.CancellationException

private const val TAG = "CompanionRive"

/**
 * The exact `.riv` contract for Noor.
 *
 * Drop the exported Rive file at `app/src/main/res/raw/noor_companion.riv`. The file is looked up
 * dynamically, so `app/src/main/res/raw/keep.xml` must stay in place to keep the release resource
 * shrinker from stripping it. The file must have:
 * - an artboard (the default artboard is used), with a state machine named [STATE_MACHINE_NAME];
 * - a ViewModel (used as the default/auto-bound ViewModel for that artboard) exposing top-level
 *   properties [INPUT_MOOD] (Number), [INPUT_AUDIO_LEVEL] (Number), and [INPUT_IS_DARK] (Boolean).
 *
 * Rive 11's Compose runtime drives state machines through Data Binding rather than legacy state
 * machine inputs. When authoring in the Rive Editor, run "Convert Inputs to ViewModels" on the
 * legacy inputs or create the ViewModel properties directly with these exact names. If the file
 * has no matching ViewModel/properties, Rive still renders; only the reactive inputs are skipped.
 *
 * [mood] values are stable numbers derived from [moodValue]; never reorder [CompanionMood] without
 * updating the mapping (and the Rive state machine transitions that read `mood`).
 */
object CompanionRiveContract {
    const val RAW_RESOURCE_NAME = "noor_companion"
    const val RAW_RESOURCE_TYPE = "raw"

    /** Artboard name; `null` uses the file's default artboard. */
    val ARTBOARD_NAME: String? = null
    const val STATE_MACHINE_NAME = "NoorStateMachine"

    const val INPUT_MOOD = "mood"
    const val INPUT_AUDIO_LEVEL = "audioLevel"
    const val INPUT_IS_DARK = "isDark"

    const val AUDIO_LEVEL_MAX = 100f

    /** Stable number mapped to the Rive `mood` property for every [CompanionMood]. */
    fun moodValue(mood: CompanionMood): Float = when (mood) {
        CompanionMood.IDLE -> 0f
        CompanionMood.WELCOMING -> 1f
        CompanionMood.LISTENING -> 2f
        CompanionMood.THINKING -> 3f
        CompanionMood.THOUGHTFUL -> 4f
        CompanionMood.EMPATHETIC -> 5f
        CompanionMood.WAITING -> 6f
        CompanionMood.SPEAKING -> 7f
        CompanionMood.CELEBRATING -> 8f
        CompanionMood.ENCOURAGING -> 9f
        CompanionMood.PAUSED -> 10f
        CompanionMood.ERROR -> 11f
        CompanionMood.SERIOUS -> 12f
        CompanionMood.DISAPPOINTED -> 13f
    }

    /** Maps a 0..1 audio level onto the Rive `audioLevel` range of 0..100. */
    fun audioLevelValue(audioLevel: Float): Float =
        audioLevel.coerceIn(0f, 1f) * AUDIO_LEVEL_MAX

    /** Resolves `R.raw.noor_companion` at runtime so the app builds before the asset exists. */
    fun resolveRawResourceId(context: Context): Int = runCatching {
        context.resources.getIdentifier(RAW_RESOURCE_NAME, RAW_RESOURCE_TYPE, context.packageName)
    }.getOrDefault(0)
}

/**
 * Process-wide, idempotent Rive native initialization with debug-only Logcat logging.
 * Never throws: a failed init leaves [initialize] returning `false`, so Noor stays on Canvas.
 */
object CompanionRiveRuntime {
    private val lock = Any()

    @Volatile
    private var initialized = false

    @Volatile
    private var failed = false

    fun initialize(context: Context, enableDebugLogging: Boolean = false): Boolean {
        if (enableDebugLogging) {
            runCatching { RiveLog.logger = RiveLog.LogcatLogger() }
        }
        if (initialized) return true
        if (failed) return false

        synchronized(lock) {
            if (initialized) return true
            if (failed) return false
            return try {
                RiveCore.init(context.applicationContext)
                initialized = true
                true
            } catch (error: Throwable) {
                // Native library loading can fail with UnsatisfiedLinkError, not just Exception.
                failed = true
                RiveLog.e(TAG, error) { "Rive init failed; Noor will keep using Compose Canvas" }
                false
            }
        }
    }
}

/**
 * Renders [mood] with Rive when `res/raw/noor_companion.riv` exists and satisfies the contract,
 * otherwise renders [canvasFallback]. Loading and all failure modes degrade to the Canvas rig and
 * never throw.
 */
@Composable
internal fun CompanionRiveOrCanvas(
    mood: CompanionMood,
    modifier: Modifier,
    size: Dp,
    audioLevel: Float,
    contentDescription: String?,
    isDark: Boolean,
    animationsEnabled: Boolean,
    canvasFallback: @Composable () -> Unit
) {
    val context = LocalContext.current
    val rawResId = remember(context) { CompanionRiveContract.resolveRawResourceId(context) }
    if (rawResId == 0) {
        canvasFallback()
        return
    }

    val riveReady = remember(rawResId) {
        CompanionRiveRuntime.initialize(context, enableDebugLogging = BuildConfig.DEBUG)
    }
    if (!riveReady) {
        canvasFallback()
        return
    }

    // Kept above the file-result branches so the worker is created once and reused while Noor
    // stays mounted (for example across onboarding slides).
    val workerError = remember { mutableStateOf<Throwable?>(null) }
    val worker = rememberRiveWorkerOrNull(errorState = workerError, autoPoll = true)
    if (worker == null) {
        LaunchedEffect(workerError.value) {
            workerError.value?.let { error ->
                RiveLog.e(TAG, error) { "Rive worker unavailable; using Canvas Noor" }
            }
        }
        canvasFallback()
        return
    }

    val source = remember(rawResId, context) {
        RiveFileSource.RawRes(rawResId, context.resources)
    }
    val fileResult = rememberRiveFile(source, worker)
    val file = (fileResult as? Result.Success)?.value
    if (file == null) {
        if (fileResult is Result.Error) {
            LaunchedEffect(fileResult) {
                RiveLog.e(TAG, fileResult.throwable) {
                    "Noor .riv failed to load; using Canvas Noor"
                }
            }
        }
        canvasFallback()
        return
    }

    CompanionRiveContent(
        file = file,
        mood = mood,
        modifier = modifier,
        size = size,
        audioLevel = audioLevel,
        contentDescription = contentDescription,
        isDark = isDark,
        animationsEnabled = animationsEnabled,
        canvasFallback = canvasFallback
    )
}

@Composable
private fun CompanionRiveContent(
    file: RiveFile,
    mood: CompanionMood,
    modifier: Modifier,
    size: Dp,
    audioLevel: Float,
    contentDescription: String?,
    isDark: Boolean,
    animationsEnabled: Boolean,
    canvasFallback: @Composable () -> Unit
) {
    // Same lifecycle as Rive's rememberArtboard, but created defensively so worker/context errors
    // fall back to Canvas instead of throwing during composition.
    val artboard = remember(file) {
        runCatching { Artboard.fromFile(file, CompanionRiveContract.ARTBOARD_NAME) }
            .onFailure { RiveLog.e(TAG, it) { "Unable to create Noor artboard" } }
            .getOrNull()
    }
    if (artboard == null) {
        canvasFallback()
        return
    }
    DisposableEffect(artboard) {
        onDispose { runCatching { artboard.close() } }
    }

    // Rive 11 creates artboards/state machines eagerly by name, so verify the contract exists
    // before asking Rive to render an invalid handle.
    val stateMachineNames by produceState<Set<String>?>(initialValue = null, artboard) {
        value = runSuspendCatching { artboard.getStateMachineNames().toSet() }
            .onFailure {
                RiveLog.w(TAG) { "Unable to query Noor state machines: ${it.message}" }
            }
            .getOrNull()
    }
    val names = stateMachineNames
    val expectedStateMachine = CompanionRiveContract.STATE_MACHINE_NAME
    if (names == null || expectedStateMachine !in names) {
        if (names != null) {
            LaunchedEffect(artboard) {
                RiveLog.w(TAG) {
                    "Noor .riv missing state machine '$expectedStateMachine' (found $names); " +
                        "using Canvas Noor"
                }
            }
        }
        canvasFallback()
        return
    }

    // Same lifecycle as Rive's rememberStateMachine, created defensively for zero-crash fallback.
    val stateMachine = remember(artboard, names) {
        runCatching { StateMachine.fromArtboard(artboard, expectedStateMachine) }
            .onFailure { RiveLog.e(TAG, it) { "Unable to create '$expectedStateMachine'" } }
            .getOrNull()
    }
    if (stateMachine == null) {
        canvasFallback()
        return
    }
    DisposableEffect(stateMachine) {
        onDispose { runCatching { stateMachine.close() } }
    }

    // ViewModel binding is created asynchronously because Rive's metadata queries are suspending.
    // While it resolves (or if the .riv has no ViewModel) Rive renders with null binding.
    val binding by produceState<RiveViewModelBinding?>(initialValue = null, file) {
        val resolved = discoverViewModelBinding(file)
        value = resolved
        awaitDispose { resolved?.instance?.let { runCatching { it.close() } } }
    }
    val viewModel = binding?.instance
    val boundProperties = binding?.properties.orEmpty()

    val moodValue = CompanionRiveContract.moodValue(mood)
    val audioLevelValue = CompanionRiveContract.audioLevelValue(audioLevel)

    LaunchedEffect(viewModel, boundProperties, moodValue, audioLevelValue, isDark) {
        val instance = viewModel ?: return@LaunchedEffect
        if (CompanionRiveContract.INPUT_MOOD in boundProperties) {
            runCatching { instance.setNumber(CompanionRiveContract.INPUT_MOOD, moodValue) }
                .onFailure { RiveLog.w(TAG) { "Failed to set Noor mood: ${it.message}" } }
        }
        if (CompanionRiveContract.INPUT_AUDIO_LEVEL in boundProperties) {
            runCatching {
                instance.setNumber(CompanionRiveContract.INPUT_AUDIO_LEVEL, audioLevelValue)
            }.onFailure { RiveLog.w(TAG) { "Failed to set Noor audioLevel: ${it.message}" } }
        }
        if (CompanionRiveContract.INPUT_IS_DARK in boundProperties) {
            runCatching { instance.setBoolean(CompanionRiveContract.INPUT_IS_DARK, isDark) }
                .onFailure { RiveLog.w(TAG) { "Failed to set Noor isDark: ${it.message}" } }
        }
    }

    // Reduced motion: `playing = false` holds the current frame. Briefly pulse playback when the
    // mood/theme changes so the freshly applied ViewModel values are drawn once, then freeze again.
    var staticRedrawPulse by remember { mutableStateOf(false) }
    LaunchedEffect(animationsEnabled, viewModel, moodValue, isDark) {
        if (!animationsEnabled) {
            staticRedrawPulse = true
            withFrameNanos { }
            withFrameNanos { }
            staticRedrawPulse = false
        }
    }

    val semanticsModifier = if (!contentDescription.isNullOrBlank()) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    Rive(
        file = file,
        modifier = modifier.then(semanticsModifier).size(size),
        playing = animationsEnabled || staticRedrawPulse,
        artboard = artboard,
        stateMachine = stateMachine,
        viewModelInstance = viewModel,
        fit = Fit.Contain(),
        backgroundColor = Color.Transparent.toArgb(),
        // Noor is decorative in most layouts; never swallow scrolls/taps aimed at the screen.
        pointerInputMode = RivePointerInputMode.PassThrough
    )
}

private data class RiveViewModelBinding(
    val instance: ViewModelInstance,
    val properties: Set<String>
)

private val contractProperties = listOf(
    CompanionRiveContract.INPUT_MOOD,
    CompanionRiveContract.INPUT_AUDIO_LEVEL,
    CompanionRiveContract.INPUT_IS_DARK
)

/**
 * Finds the ViewModel that exposes the most Noor contract properties and creates a blank instance
 * with default values. Returns `null` (never throws) if the file has no ViewModel or creation fails.
 */
private suspend fun discoverViewModelBinding(file: RiveFile): RiveViewModelBinding? {
    val viewModelNames = runSuspendCatching { file.getViewModelNames() }
        .onFailure { RiveLog.w(TAG) { "Unable to query Noor ViewModels: ${it.message}" } }
        .getOrNull()
        .orEmpty()
    if (viewModelNames.isEmpty()) return null

    var selectedName: String? = null
    var selectedProperties: Set<String> = emptySet()
    var selectedScore = 0

    for (name in viewModelNames) {
        val properties = runSuspendCatching { file.getViewModelProperties(name) }
            .getOrNull()
            .orEmpty()
            .map(ViewModel.Property::name)
            .toSet()
        val score = contractProperties.count { it in properties }
        if (score > selectedScore) {
            selectedScore = score
            selectedName = name
            selectedProperties = properties
        }
    }

    val viewModelName = selectedName ?: return null
    if (selectedScore < contractProperties.size) {
        RiveLog.w(TAG) {
            "Noor ViewModel '$viewModelName' exposes $selectedScore/${contractProperties.size} " +
                "contract properties (missing ${contractProperties.filterNot { it in selectedProperties }})"
        }
    }

    val instance = runCatching {
        ViewModelInstance.fromFile(
            file,
            ViewModelSource.Named(viewModelName).blankInstance()
        )
    }.onFailure {
        RiveLog.e(TAG, it) { "Unable to create Noor ViewModel instance for '$viewModelName'" }
    }.getOrNull() ?: return null

    return RiveViewModelBinding(instance, selectedProperties)
}

/** Like [runCatching], but rethrows coroutine cancellation so callers cancel normally. */
private suspend fun <T> runSuspendCatching(block: suspend () -> T): kotlin.Result<T> = try {
    kotlin.Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (error: Throwable) {
    kotlin.Result.failure(error)
}
