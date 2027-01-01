package com.yash.futureyou.presentation.play

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

internal const val CLOUD_SPEECH_PRIVACY_NOTICE =
    "Uses your device's speech service; audio may be sent to Google's servers for recognition."

internal data class SpeechRecognizerSetup(
    val recognizer: RobustSpeechRecognizer?,
    val usesCloudFallback: Boolean
)

/**
 * Terminal recognizer failures after which trying the next engine (on-device -> system/cloud ->
 * explicit Google service) can recover the session instead of showing a dead-end error.
 */
private val RECOVERABLE_ENGINE_ERRORS = setOf(
    SpeechRecognizer.ERROR_CLIENT,
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
    SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT
)

/**
 * Drop-in replacement for the platform [SpeechRecognizer] used by the Play stages.
 *
 * Why this exists: on some OEM builds (notably Xiaomi/HyperOS) the preferred on-device recognizer
 * reports available but its session fails with [SpeechRecognizer.ERROR_CLIENT] or a language error,
 * while the Google network recognizer works. The platform class itself offers no fallback, so this
 * wrapper owns an ordered engine list and transparently recreates + restarts the session once per
 * engine, forwarding only the final failure to the stage's [RecognitionListener].
 *
 * The public surface matches the subset of [SpeechRecognizer] the stages use, so call sites stay
 * unchanged.
 */
internal class RobustSpeechRecognizer(private val appContext: Context) {

    private var delegate: SpeechRecognizer? = null
    private var externalListener: RecognitionListener? = null
    private var sessionIntent: Intent? = null
    private var engineIndex = 0
    private var engines: List<Engine> = emptyList()
    private var sessionActive = false

    private enum class Engine { ON_DEVICE, SYSTEM, GOOGLE_COMPONENT }

    fun setRecognitionListener(listener: RecognitionListener) {
        externalListener = listener
    }

    fun startListening(intent: Intent?) {
        sessionIntent = intent
        sessionActive = true
        engines = buildEngineList()
        engineIndex = 0
        startCurrentEngine()
    }

    fun stopListening() {
        runCatching { delegate?.stopListening() }
    }

    fun cancel() {
        sessionActive = false
        runCatching { delegate?.cancel() }
    }

    fun destroy() {
        sessionActive = false
        externalListener = null
        destroyDelegate()
    }

    private fun buildEngineList(): List<Engine> {
        val list = mutableListOf<Engine>()
        // Cloud/system Google engine first: on-device offline models are frequently missing or
        // fail instantly on OEM builds (Xiaomi/HyperOS), which made the mic flash and error out.
        if (runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)) {
            list += Engine.SYSTEM
        }
        // Explicit Google RecognitionService as a second cloud option on GMS devices.
        if (isGoogleAppInstalled()) list += Engine.GOOGLE_COMPONENT
        val onDeviceAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)
        } else {
            false
        }
        if (onDeviceAvailable) list += Engine.ON_DEVICE
        if (list.isEmpty()) list += Engine.SYSTEM // let the platform emit the real error
        return list.distinct()
    }

    private fun isGoogleAppInstalled(): Boolean = runCatching {
        appContext.packageManager.getPackageInfo(GOOGLE_APP_PACKAGE, 0)
        true
    }.getOrDefault(false)

    private fun startCurrentEngine() {
        destroyDelegate()
        val engine = engines.getOrNull(engineIndex)
        if (engine == null) {
            externalListener?.onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        val recognizer = createEngine(engine)
        if (recognizer == null) {
            // Engine could not even be created — move to the next one.
            engineIndex += 1
            startCurrentEngine()
            return
        }
        delegate = recognizer
        recognizer.setRecognitionListener(engineListener)
        runCatching { recognizer.startListening(sessionIntent) }
            .onFailure {
                // startListening threw synchronously — try the next engine.
                engineIndex += 1
                startCurrentEngine()
            }
    }

    private fun createEngine(engine: Engine): SpeechRecognizer? = runCatching {
        when (engine) {
            Engine.ON_DEVICE ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(appContext)
                }
            Engine.SYSTEM -> SpeechRecognizer.createSpeechRecognizer(appContext)
            Engine.GOOGLE_COMPONENT ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SpeechRecognizer.createSpeechRecognizer(
                        appContext,
                        ComponentName(GOOGLE_APP_PACKAGE, GOOGLE_RECOGNITION_SERVICE)
                    )
                } else {
                    // ComponentName overload is API 31; the default factory already binds Google on <31.
                    SpeechRecognizer.createSpeechRecognizer(appContext)
                }
        }
    }.getOrNull()

    private fun destroyDelegate() {
        runCatching { delegate?.cancel() }
        runCatching { delegate?.destroy() }
        delegate = null
    }

    private val engineListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            externalListener?.onReadyForSpeech(params)
        }

        override fun onBeginningOfSpeech() {
            externalListener?.onBeginningOfSpeech()
        }

        override fun onRmsChanged(rmsdB: Float) {
            externalListener?.onRmsChanged(rmsdB)
        }

        override fun onBufferReceived(buffer: ByteArray?) {
            externalListener?.onBufferReceived(buffer)
        }

        override fun onEndOfSpeech() {
            externalListener?.onEndOfSpeech()
        }

        override fun onError(error: Int) {
            Log.w(TAG, "speech engine error=$error engine=${engines.getOrNull(engineIndex)}")
            val canFallback = sessionActive &&
                error in RECOVERABLE_ENGINE_ERRORS &&
                engineIndex < engines.lastIndex
            if (canFallback) {
                // Transparent recovery: swap engine and restart the same session. The stage keeps
                // its LISTENING state and never sees this first failure.
                engineIndex += 1
                startCurrentEngine()
            } else {
                sessionActive = false
                externalListener?.onError(error)
            }
        }

        override fun onResults(results: Bundle?) {
            sessionActive = false
            externalListener?.onResults(results)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            externalListener?.onPartialResults(partialResults)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {
            externalListener?.onEvent(eventType, params)
        }
    }

    private companion object {
        const val TAG = "KivoSpeech"
        const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"
        const val GOOGLE_RECOGNITION_SERVICE =
            "com.google.android.voicesearch.serviceapi.GoogleRecognitionService"
    }
}

/**
 * Prefer Android's on-device recognizer (API 31+) when the device reports it available.
 * Otherwise flag cloud recognition so the caller can show the privacy notice. The returned
 * [RobustSpeechRecognizer] still falls back to cloud/Google engines if the preferred one fails.
 */
internal fun createPreferredSpeechRecognizer(context: Context): SpeechRecognizerSetup {
    val appContext = context.applicationContext
    val onDeviceAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)
    } else {
        false
    }
    val anyAvailable = onDeviceAvailable ||
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false) ||
        runCatching {
            appContext.packageManager.getPackageInfo("com.google.android.googlequicksearchbox", 0)
            true
        }.getOrDefault(false)

    return if (anyAvailable) {
        SpeechRecognizerSetup(
            recognizer = RobustSpeechRecognizer(appContext),
            usesCloudFallback = !onDeviceAvailable
        )
    } else {
        SpeechRecognizerSetup(recognizer = null, usesCloudFallback = false)
    }
}

/**
 * Recognition intent tuned for a calm read-aloud: cloud recognition (offline forcing caused instant
 * failures on OEM engines), partial results, and generous silence windows so the mic does not cut
 * off mid-sentence.
 */
internal fun preferredSpeechIntent(context: Context): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        // Do NOT force offline: missing offline models made sessions end immediately with errors.
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        // Keep the session open through natural pauses (milliseconds; honored by Google's engine).
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2500)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 5000)
    }

/** User-facing explanation for a platform [SpeechRecognizer] error code. */
internal fun speechErrorMessage(error: Int): String = when (error) {
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
        "Microphone permission is needed for speech. Tap RETRY to allow it, or I Read It to continue."
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
    SpeechRecognizer.ERROR_SERVER ->
        "Speech service is offline right now. Tap RETRY, or I Read It to continue."
    SpeechRecognizer.ERROR_NO_MATCH,
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
        "Didn't catch that clearly. Tap RETRY, or I Read It to continue."
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
        "This device's speech engine lacks the English model. Tap RETRY to try another engine, or I Read It."
    SpeechRecognizer.ERROR_AUDIO ->
        "The microphone is busy or unavailable. Close other mic apps, then tap RETRY."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
        "Speech engine is busy. Tap RETRY in a moment, or I Read It to continue."
    else ->
        "Speech recognition isn't available right now. Tap RETRY, or I Read It to continue."
}
