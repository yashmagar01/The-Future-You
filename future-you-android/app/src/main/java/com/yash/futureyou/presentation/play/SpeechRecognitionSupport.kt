package com.yash.futureyou.presentation.play

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

internal const val CLOUD_SPEECH_PRIVACY_NOTICE =
    "Uses your device's speech service; audio may be sent to Google's servers for recognition."

internal data class SpeechRecognizerSetup(
    val recognizer: SpeechRecognizer?,
    val usesCloudFallback: Boolean
)

/**
 * Prefer Android's on-device recognizer (API 31+) when the device reports it available.
 * Otherwise fall back to the system recognizer and flag that audio may leave the device so the
 * caller can show a privacy notice before the user starts speaking.
 */
internal fun createPreferredSpeechRecognizer(context: Context): SpeechRecognizerSetup {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val onDeviceAvailable = runCatching {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        }.getOrDefault(false)
        if (onDeviceAvailable) {
            val onDevice = runCatching {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            }.getOrNull()
            if (onDevice != null) {
                return SpeechRecognizerSetup(recognizer = onDevice, usesCloudFallback = false)
            }
        }
    }

    return runCatching {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizerSetup(
                recognizer = SpeechRecognizer.createSpeechRecognizer(context),
                usesCloudFallback = true
            )
        } else {
            SpeechRecognizerSetup(recognizer = null, usesCloudFallback = false)
        }
    }.getOrElse { SpeechRecognizerSetup(recognizer = null, usesCloudFallback = false) }
}

/** Recognition intent that explicitly prefers offline processing on every API level. */
internal fun preferredSpeechIntent(context: Context): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    }
