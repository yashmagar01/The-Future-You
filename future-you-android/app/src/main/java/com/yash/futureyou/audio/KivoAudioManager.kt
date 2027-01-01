package com.yash.futureyou.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Bundled audio locations under `app/src/main/assets/`. */
object KivoAudioPaths {
    const val ONBOARDING_DIR = "audio/onboarding"
    const val PLAY_LEVELS_DIR = "audio/play/levels"
    const val PLAY_FEEDBACK_DIR = "audio/play/feedback"
    const val SFX_DIR = "audio/sfx"

    const val ONBOARDING_WELCOME = "$ONBOARDING_DIR/welcome.mp3"
    const val ONBOARDING_REALITY_CHECK = "$ONBOARDING_DIR/kivo_onboarding_reality_check.wav"
    const val ONBOARDING_DISAPPOINTED = "$ONBOARDING_DIR/kivo_onboarding_disappointed.wav"
    const val ONBOARDING_EMPATHY = "$ONBOARDING_DIR/empathy.mp3"
    const val ONBOARDING_EXCITED = "$ONBOARDING_DIR/excited.mp3"
    const val ONBOARDING_COMMIT = "$ONBOARDING_DIR/commit.mp3"

    const val FEEDBACK_NICE_JOB = "$PLAY_FEEDBACK_DIR/nice_job.mp3"
    const val FEEDBACK_TRY_AGAIN = "$PLAY_FEEDBACK_DIR/try_again.mp3"
    const val FEEDBACK_LEVEL_COMPLETE = "$PLAY_FEEDBACK_DIR/level_complete.mp3"

    /**
     * Canonical semantic narration clip for a level number:
     * `audio/play/levels/kivo_level_01.wav` … `kivo_level_18.wav`.
     *
     * This is a *naming convention only* — playback always prefers the explicit
     * `voiceAssetPath` shipped in `levels.json` and never falls back to the old positional
     * `levelN.mp3` files (whose topics belonged to the previous catalog order).
     */
    fun semanticLevel(levelNumber: Int, extension: String = "wav"): String {
        val padded = levelNumber.coerceIn(1, 99).toString().padStart(2, '0')
        val ext = extension.lowercase().removePrefix(".")
        return "$PLAY_LEVELS_DIR/kivo_level_$padded.$ext"
    }
}

/**
 * Pure path resolution for level narration clips (no Android dependencies, unit-testable).
 *
 * Resolution order:
 * 1. The catalog's explicit `voiceAssetPath` wins. Its extension may differ on disk —
 *    `.wav`, `.mp3`, and `.ogg` siblings are all accepted.
 * 2. If the catalog path is blank/missing on disk, the semantic `kivo_level_NN` clip is tried
 *    in `.wav` → `.mp3` → `.ogg` order.
 * 3. Legacy positional clips (`audio/play/levels/level3.mp3`, … from the old level order) are
 *    ALWAYS rejected — even when explicitly configured — so a stale mapping can never make one
 *    level play another level's voice.
 * 4. Returns null when no real bundled clip exists. The caller stays silent; the app never
 *    falls back to robotic text-to-speech.
 */
object LevelVoiceResolver {

    val SUPPORTED_EXTENSIONS: List<String> = listOf("wav", "mp3", "ogg")

    /** Old positional naming from the pre-18-level re-order catalog, e.g. `level7.mp3`. */
    private val LEGACY_POSITIONAL =
        Regex("(^|/)level\\d+\\.(mp3|wav|ogg)$", RegexOption.IGNORE_CASE)

    /** True for stale positional clips that must never be played again. */
    fun isLegacyPositional(path: String?): Boolean =
        !path.isNullOrBlank() && LEGACY_POSITIONAL.containsMatchIn(path)

    fun resolve(
        configuredPath: String?,
        levelNumber: Int,
        assetExists: (String) -> Boolean
    ): String? {
        val candidates = linkedSetOf<String>()

        fun addWithExtensionVariants(path: String?) {
            if (path.isNullOrBlank()) return
            // Hard block: a stale JSON value must not resurrect a mismatched legacy clip.
            if (isLegacyPositional(path)) return
            candidates += path
            val dot = path.lastIndexOf('.')
            if (dot > 0) {
                val base = path.substring(0, dot)
                SUPPORTED_EXTENSIONS.forEach { ext -> candidates += "$base.$ext" }
            }
        }

        addWithExtensionVariants(configuredPath)
        addWithExtensionVariants(KivoAudioPaths.semanticLevel(levelNumber, "wav"))

        return candidates.firstOrNull { candidate ->
            !isLegacyPositional(candidate) &&
                runCatching { assetExists(candidate) }.getOrDefault(false)
        }
    }
}

/** Tiny zero-lag sound effects loaded through [SoundPool]. */
enum class KivoSfx(val fileName: String) {
    TAP_POP("tap_pop.ogg"),
    CORRECT_CHIME("correct_chime.ogg"),
    WRONG_SOFT("wrong_soft.ogg"),
    LEVEL_WIN("level_win.ogg"),
    CHEST_OPEN("chest_open.ogg"),
    SPARKLE("sparkle.ogg"),
    HOP("hop.ogg")
}

/**
 * Lifecycle-safe, bundled-asset audio engine for Kivo.
 *
 * Voice: one lazily created Media3 [ExoPlayer] is reused for every clip. Starting a new clip stops
 * and clears the previous media item first so old decoders/buffers are released immediately.
 *
 * SFX: a lightweight [SoundPool] preloads the seven tiny Ogg effects from `assets/audio/sfx/`.
 *
 * Missing assets are silent no-ops: no crash, no toast, and never a synthetic speech fallback.
 * Mute state is shared app-wide through [muted] so Onboarding and Play stay in sync.
 */
@Stable
class KivoAudioManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val assetPresence = mutableMapOf<String, Boolean>()

    private var exoPlayer: ExoPlayer? = null
    private var activeVoicePath: String? = null
    private var pulseJob: Job? = null

    /** True while Kivo's bundled voice clip is playing. */
    var isSpeaking by mutableStateOf(false)
        private set

    /**
     * Smoothed 0f..1f speaking pulse. Read inside Kivo's draw/layer scope so beak and halo animate
     * with the voice without recomposing whole screens.
     */
    private val _audioLevel = mutableFloatStateOf(0f)
    val audioLevel: State<Float> get() = _audioLevel

    /** Shared mute state, mirrored from [muted] for convenient reads in Compose. */
    val isMuted: Boolean get() = muted.value

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<KivoSfx, Int>()
    private val extractedSfxFiles = mutableListOf<File>()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                updateSpeaking(true)
            } else if (exoPlayer?.playbackState != Player.STATE_ENDED) {
                updateSpeaking(false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                activeVoicePath = null
                runCatching { exoPlayer?.clearMediaItems() }
                updateSpeaking(false)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Missing or unreadable clip: drop it quietly.
            activeVoicePath = null
            resetPlayerQuietly()
            updateSpeaking(false)
        }
    }

    init {
        // SoundPool files are tiny; loading them upfront keeps feedback instant.
        runCatching { preloadSfx() }
    }

    /** True when [assetPath] exists in the APK's assets. */
    fun hasAsset(assetPath: String): Boolean {
        assetPresence[assetPath]?.let { return it }
        val exists = runCatching {
            appContext.assets.open(assetPath).use { true }
        }.getOrDefault(false)
        assetPresence[assetPath] = exists
        return exists
    }

    /** True when the onboarding clip for [assetPath] is bundled. */
    fun hasOnboardingVoice(assetPath: String?): Boolean =
        !assetPath.isNullOrBlank() && hasAsset(assetPath)

    /**
     * Plays (or swaps to) a bundled voice clip. Returns false silently when muted or missing.
     */
    fun playVoice(assetPath: String): Boolean {
        if (assetPath.isBlank() || isMuted) {
            stopVoice()
            return false
        }
        if (!hasAsset(assetPath)) {
            stopVoice()
            return false
        }
        val player = ensurePlayer() ?: return false

        // Tear down the previous clip before attaching the new one so old buffers are freed now.
        activeVoicePath = null
        runCatching {
            player.stop()
            player.clearMediaItems()
        }
        activeVoicePath = assetPath
        val started = runCatching {
            player.setMediaItem(MediaItem.fromUri("asset:///$assetPath"))
            player.prepare()
            player.playWhenReady = true
            player.play()
        }.isSuccess
        if (!started) {
            activeVoicePath = null
            resetPlayerQuietly()
            updateSpeaking(false)
            return false
        }
        updateSpeaking(true)
        return true
    }

    fun playOnboardingVoice(assetPath: String?): Boolean =
        if (assetPath.isNullOrBlank()) false else playVoice(assetPath)

    /**
     * Plays the level's explicit narration clip ([configuredPath] from `levels.json`).
     * Resolves extension variants and the semantic `kivo_level_NN` default, hard-blocks legacy
     * positional clips, and stays silent when no clip is bundled. Never uses text-to-speech.
     */
    fun playLevelVoice(configuredPath: String?, levelNumber: Int): Boolean {
        val resolved = LevelVoiceResolver.resolve(configuredPath, levelNumber) { path ->
            hasAsset(path)
        }
        if (resolved == null) {
            stopVoice()
            return false
        }
        return playVoice(resolved)
    }

    /** Plays a short feedback voice clip from `audio/play/feedback/`. */
    fun playFeedbackVoice(feedbackAssetPath: String): Boolean = playVoice(feedbackAssetPath)

    /** Pauses the current clip (used on Lifecycle.Event.ON_STOP). */
    fun pauseVoice() {
        runCatching { exoPlayer?.pause() }
        updateSpeaking(false)
    }

    /** Stops the current clip and clears its media item/buffers. */
    fun stopVoice() {
        activeVoicePath = null
        resetPlayerQuietly()
        updateSpeaking(false)
    }

    /** Lifecycle ON_STOP hook: pause narration and sound effects. */
    fun onStop() {
        pauseVoice()
        runCatching { soundPool?.autoPause() }
    }

    /** Lifecycle ON_START hook: allow queued SFX to resume. */
    fun onStart() {
        runCatching { soundPool?.autoResume() }
    }

    /** Updates the shared mute state and immediately silences an active voice clip. */
    fun setMuted(muted: Boolean) {
        mutedState.value = muted
        if (muted) stopVoice()
    }

    fun toggleMuted() {
        setMuted(!isMuted)
    }

    // ---- SFX ---------------------------------------------------------------------------------

    private fun ensureSoundPool(): SoundPool? {
        soundPool?.let { return it }
        return runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()
                .also { soundPool = it }
        }.getOrNull()
    }

    private fun preloadSfx() {
        val pool = ensureSoundPool() ?: return
        KivoSfx.entries.forEach { sfx -> loadSfx(pool, sfx) }
    }

    private fun loadSfx(pool: SoundPool, sfx: KivoSfx): Int? {
        soundIds[sfx]?.let { if (it != 0) return it }
        val path = "${KivoAudioPaths.SFX_DIR}/${sfx.fileName}"
        if (!hasAsset(path)) return null
        val direct = runCatching {
            appContext.assets.openFd(path).use { afd ->
                pool.load(afd, 1)
            }
        }.getOrDefault(0)
        val id = if (direct != 0) {
            direct
        } else {
            // AAPT can compress some assets; fall back to a cache copy so SoundPool still loads it.
            runCatching {
                val dir = File(appContext.cacheDir, "kivo_sfx").apply { mkdirs() }
                val out = File(dir, sfx.fileName)
                appContext.assets.open(path).use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
                extractedSfxFiles += out
                pool.load(out.absolutePath, 1)
            }.getOrDefault(0)
        }
        if (id != 0) soundIds[sfx] = id
        return id.takeIf { it != 0 }
    }

    /** Plays an instant SFX. Missing files and asset errors are silently skipped. */
    fun playSfx(sfx: KivoSfx) {
        if (isMuted) return
        val pool = ensureSoundPool() ?: return
        val id = soundIds[sfx] ?: loadSfx(pool, sfx) ?: return
        val volume = if (sfx == KivoSfx.HOP || sfx == KivoSfx.TAP_POP) 0.72f else 0.92f
        runCatching { pool.play(id, volume, volume, 1, 0, 1f) }
    }

    // ---- Release -----------------------------------------------------------------------------

    /** Releases native players and cancels the speaking pulse. Call from DisposableEffect. */
    fun release() {
        stopVoice()
        runCatching { exoPlayer?.removeListener(playerListener) }
        runCatching { exoPlayer?.release() }
        exoPlayer = null
        runCatching { soundPool?.release() }
        soundPool = null
        soundIds.clear()
        extractedSfxFiles.forEach { runCatching { it.delete() } }
        extractedSfxFiles.clear()
        scope.cancel()
    }

    // ---- ExoPlayer internals -----------------------------------------------------------------

    private fun ensurePlayer(): ExoPlayer? {
        exoPlayer?.let { return it }
        return runCatching {
            val player = ExoPlayer.Builder(appContext).build()
            runCatching {
                player.setAudioAttributes(
                    Media3AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    /* handleAudioFocus = */ true
                )
            }
            player.addListener(playerListener)
            exoPlayer = player
            player
        }.getOrNull()
    }

    private fun resetPlayerQuietly() {
        runCatching {
            exoPlayer?.let { player ->
                player.stop()
                player.clearMediaItems()
            }
        }
    }

    // ---- Speaking pulse ----------------------------------------------------------------------

    private fun updateSpeaking(speaking: Boolean) {
        if (isSpeaking == speaking) return
        isSpeaking = speaking
        if (speaking) startPulse() else stopPulse()
    }

    private fun startPulse() {
        if (pulseJob?.isActive == true) return
        pulseJob = scope.launch {
            var t = 0f
            while (isActive) {
                t += 0.033f
                // Speech-like envelope: syllable gate x flutter, smoothed so the beak moves naturally.
                val gate = 0.55f + 0.45f * sin(t * 9.3f)
                val flutter = abs(sin(t * 13.1f + 0.4f) * cos(t * 5.7f))
                val target = (0.18f + 0.82f * gate * flutter).coerceIn(0f, 1f)
                _audioLevel.floatValue += (target - _audioLevel.floatValue) * 0.36f
                delay(33L)
            }
        }
    }

    private fun stopPulse() {
        pulseJob?.cancel()
        pulseJob = null
        _audioLevel.floatValue = 0f
    }

    companion object {
        private val mutedState = MutableStateFlow(false)

        /** App-wide mute state shared by Onboarding and Play. */
        val muted: StateFlow<Boolean> = mutedState.asStateFlow()

        fun setMutedGlobally(muted: Boolean) {
            mutedState.value = muted
        }
    }
}

/**
 * Remembers a lifecycle-aware [KivoAudioManager] for the current screen. Pauses on ON_STOP,
 * resumes SFX handling on ON_START, and releases cleanly on dispose.
 */
@Composable
fun rememberKivoAudioManager(): KivoAudioManager {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manager = remember(context) { KivoAudioManager(context) }

    DisposableEffect(manager, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> manager.onStop()
                Lifecycle.Event.ON_START -> manager.onStart()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            manager.release()
        }
    }
    return manager
}
