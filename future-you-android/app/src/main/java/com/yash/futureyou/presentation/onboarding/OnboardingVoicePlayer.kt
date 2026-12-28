package com.yash.futureyou.presentation.onboarding

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.yash.futureyou.presentation.components.CompanionMood
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lifecycle-safe voice narrator for onboarding beats.
 *
 * Design goals:
 *  - ONE lazily-created ExoPlayer instance is reused for every onboarding slide. Switching clips
 *    calls stop() -> clearMediaItems() -> setMediaItem() -> prepare() -> play() so the previous
 *    clip's buffers and decoders are released immediately.
 *  - Missing compressed clips are silent no-ops (we check the asset directory first instead of
 *    letting the player log/raise errors). On an explicit user tap only, a TTS fallback reads
 *    the beat's narration until real clips are dropped into `assets/audio/onboarding/`.
 *  - The player is only allocated once an audio clip actually exists, keeping RAM at zero for
 *    users who never trigger voice.
 *  - [stop] is called on Lifecycle.Event.ON_STOP and [release] runs in DisposableEffect onDispose.
 *  - While speaking, a lightweight smoothed `audioLevel` (0f..1f) drives Noor's mouth and halo.
 */
@Stable
internal class OnboardingVoicePlayer(context: Context) {

    private enum class Source { NONE, ASSET, TTS }

    private data class SpeechRequest(val text: String, val rate: Float, val pitch: Float)

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** File names available under assets/audio/onboarding (empty when no clips are bundled yet). */
    private val assetNames: Set<String> by lazy {
        runCatching { appContext.assets.list(ONBOARDING_AUDIO_DIR)?.toSet() }.getOrNull().orEmpty()
    }

    private var exoPlayer: ExoPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTts: SpeechRequest? = null
    private var activeTtsUtteranceId: String? = null
    private var pulseJob: Job? = null
    private var source = Source.NONE

    /** True while a bundled clip or the TTS fallback is actively speaking. */
    var isSpeaking by mutableStateOf(false)
        private set

    /**
     * Smoothed 0f..1f speaking pulse; 0f whenever nothing is playing.
     * Exposed as a [State] so callers can pass it down and read it only inside Noor's draw scope.
     */
    private val _audioLevel = mutableFloatStateOf(0f)
    val audioLevel: State<Float> get() = _audioLevel

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (source != Source.ASSET) return
            if (isPlaying) {
                updateSpeaking(true)
            } else if (exoPlayer?.playbackState != Player.STATE_ENDED) {
                updateSpeaking(false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (source == Source.ASSET && playbackState == Player.STATE_ENDED) {
                source = Source.NONE
                runCatching { exoPlayer?.clearMediaItems() }
                updateSpeaking(false)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Missing/corrupt clip: drop it quietly, never spam the log or crash the story.
            if (source == Source.ASSET) {
                source = Source.NONE
                resetPlayerQuietly()
                updateSpeaking(false)
            }
        }
    }

    /** True when [path] resolves to a file currently bundled under assets/audio/onboarding. */
    fun hasAsset(path: String): Boolean {
        val name = path.substringAfterLast('/')
        return name.isNotBlank() && name in assetNames
    }

    /**
     * Called whenever the visible onboarding beat changes:
     * always stops the previous clip first, then (if unmuted and a clip exists) starts the new one.
     * While no clip is bundled yet slides stay silent; tapping the pill uses the TTS fallback.
     */
    fun onBeatChanged(beat: OnboardingBeat, muted: Boolean) {
        stop()
        if (muted) return
        val path = beat.voiceAssetPath ?: return
        if (hasAsset(path)) {
            playAsset(path)
        }
    }

    /** Plays a bundled clip on the single shared ExoPlayer. Returns false when unavailable. */
    fun playAsset(path: String): Boolean {
        if (!hasAsset(path)) return false
        stopTtsQuietly()

        val player = ensurePlayer() ?: return false
        // Tear down the previous clip before attaching the new one so old buffers are freed now.
        source = Source.NONE
        runCatching { player.stop() }

        source = Source.ASSET
        val started = runCatching {
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri("asset:///$path"))
            player.prepare()
            player.playWhenReady = true
            player.play()
        }.isSuccess

        if (!started) {
            source = Source.NONE
            resetPlayerQuietly()
            updateSpeaking(false)
            return false
        }
        updateSpeaking(true)
        return true
    }

    /**
     * Explicit user-requested fallback until a compressed clip exists: reads [text] with the
     * system TTS engine using a mood-flavoured pace/pitch.
     */
    fun speakFallback(text: String, mood: CompanionMood) {
        if (text.isBlank()) return
        stop()
        val request = SpeechRequest(
            text = text,
            rate = ttsRateFor(mood),
            pitch = ttsPitchFor(mood)
        )
        val engine = ensureTts()
        if (engine == null) {
            pendingTts = null
            return
        }
        if (ttsReady) {
            speakNow(engine, request)
        } else {
            pendingTts = request
        }
    }

    /** Stops any active clip/TTS and returns the speaking pulse to idle. Safe to call repeatedly. */
    fun stop() {
        source = Source.NONE
        pendingTts = null
        activeTtsUtteranceId = null
        resetPlayerQuietly()
        runCatching { tts?.stop() }
        updateSpeaking(false)
    }

    /** Releases every native resource; call from DisposableEffect onDispose. */
    fun release() {
        stop()
        runCatching { exoPlayer?.release() }
        exoPlayer = null
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        scope.cancel()
    }

    // ---- ExoPlayer --------------------------------------------------------------------------

    private fun ensurePlayer(): ExoPlayer? {
        exoPlayer?.let { return it }
        return runCatching {
            val player = ExoPlayer.Builder(appContext).build()
            runCatching {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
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

    // ---- TTS fallback -----------------------------------------------------------------------

    private fun ensureTts(): TextToSpeech? {
        tts?.let { return it }
        val engine = runCatching {
            TextToSpeech(appContext) { status ->
                scope.launch {
                    ttsReady = status == TextToSpeech.SUCCESS
                    val engineRef = tts
                    if (ttsReady && engineRef != null) {
                        runCatching { engineRef.language = Locale.getDefault() }
                        val pending = pendingTts
                        pendingTts = null
                        if (pending != null) speakNow(engineRef, pending)
                    } else if (!ttsReady) {
                        pendingTts = null
                    }
                }
            }
        }.getOrNull()
        if (engine != null) {
            tts = engine
            runCatching {
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        scope.launch {
                            if (source == Source.TTS && utteranceId != null && utteranceId == activeTtsUtteranceId) {
                                updateSpeaking(true)
                            }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        scope.launch { finishTtsIfCurrent(utteranceId) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        scope.launch { finishTtsIfCurrent(utteranceId) }
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        scope.launch { finishTtsIfCurrent(utteranceId) }
                    }
                })
            }
        }
        return engine
    }

    private fun speakNow(engine: TextToSpeech, request: SpeechRequest) {
        val utteranceId = UUID.randomUUID().toString()
        source = Source.TTS
        activeTtsUtteranceId = utteranceId
        val result = runCatching {
            engine.setSpeechRate(request.rate)
            engine.setPitch(request.pitch)
            engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.SUCCESS) {
            updateSpeaking(true)
        } else {
            source = Source.NONE
            activeTtsUtteranceId = null
            updateSpeaking(false)
        }
    }

    private fun finishTtsIfCurrent(utteranceId: String?) {
        if (source == Source.TTS && utteranceId != null && utteranceId == activeTtsUtteranceId) {
            source = Source.NONE
            activeTtsUtteranceId = null
            updateSpeaking(false)
        }
    }

    private fun stopTtsQuietly() {
        pendingTts = null
        activeTtsUtteranceId = null
        runCatching { tts?.stop() }
    }

    // ---- Speaking pulse ---------------------------------------------------------------------

    private fun updateSpeaking(speaking: Boolean) {
        isSpeaking = speaking
        if (speaking) startPulse() else stopPulse()
    }

    private fun startPulse() {
        if (pulseJob?.isActive == true) return
        pulseJob = scope.launch {
            var t = 0f
            while (isActive) {
                t += 0.033f
                // Cheap speech-like envelope: syllable gate x flutter, exponentially smoothed.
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

    private fun ttsRateFor(mood: CompanionMood): Float = when (mood) {
        CompanionMood.SERIOUS, CompanionMood.DISAPPOINTED -> 0.90f
        CompanionMood.EMPATHETIC, CompanionMood.THOUGHTFUL -> 0.94f
        CompanionMood.CELEBRATING, CompanionMood.ENCOURAGING -> 1.02f
        else -> 0.96f
    }

    private fun ttsPitchFor(mood: CompanionMood): Float = when (mood) {
        CompanionMood.SERIOUS, CompanionMood.DISAPPOINTED -> 0.94f
        CompanionMood.CELEBRATING, CompanionMood.ENCOURAGING -> 1.03f
        else -> 1.0f
    }
}

@Composable
internal fun rememberOnboardingVoicePlayer(): OnboardingVoicePlayer {
    val context = LocalContext.current
    // lifecycle-runtime-compose is pinned to 2.7.0, so the Compose UI LocalLifecycleOwner is used.
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(context) { OnboardingVoicePlayer(context) }

    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                player.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    return player
}
