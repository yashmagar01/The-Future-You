package com.yash.futureyou.data.storage

import android.media.MediaMetadataRetriever
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class MediaValidationResult(
    val isValid: Boolean,
    val mimeType: String,
    val fileSizeBytes: Long,
    val durationSeconds: Int,
    val width: Int? = null,
    val height: Int? = null,
    val hasAudioTrack: Boolean = false,
    val hasVideoTrack: Boolean = false,
    val errorMessage: String? = null,
    val errorCode: String? = null
)

@Singleton
class MediaValidator @Inject constructor() {

    fun validateVideo(
        file: File,
        requireAudioTrack: Boolean = true,
        maxBytes: Long = MAX_REFLECTION_UPLOAD_BYTES,
        maxDurationSeconds: Int = MAX_REFLECTION_DURATION_SECONDS
    ): MediaValidationResult {
        return validateFile(
            file = file,
            expectVideo = true,
            requireAudioTrack = requireAudioTrack,
            maxBytes = maxBytes,
            maxDurationSeconds = maxDurationSeconds
        )
    }

    fun validateAudio(
        file: File,
        maxBytes: Long = MAX_REFLECTION_UPLOAD_BYTES,
        maxDurationSeconds: Int = MAX_REFLECTION_DURATION_SECONDS
    ): MediaValidationResult {
        return validateFile(
            file = file,
            expectVideo = false,
            requireAudioTrack = true,
            maxBytes = maxBytes,
            maxDurationSeconds = maxDurationSeconds
        )
    }

    private fun validateFile(
        file: File,
        expectVideo: Boolean,
        requireAudioTrack: Boolean,
        maxBytes: Long,
        maxDurationSeconds: Int
    ): MediaValidationResult {
        val exists = file.exists()
        val readable = exists && file.canRead()
        val size = if (exists) file.length() else 0L

        if (!exists || !readable || size <= 0L || size > maxBytes) {
            return validateMediaStats(
                exists = exists,
                readable = readable,
                fileSizeBytes = size,
                durationMs = 0L,
                hasVideoTrack = false,
                hasAudioTrack = false,
                width = null,
                height = null,
                mimeType = if (expectVideo) DEFAULT_VIDEO_MIME else DEFAULT_AUDIO_MIME,
                expectVideo = expectVideo,
                requireAudioTrack = requireAudioTrack,
                containerReadable = false,
                maxBytes = maxBytes,
                maxDurationSeconds = maxDurationSeconds
            )
        }

        val retriever = MediaMetadataRetriever()
        var containerReadable = false
        var durationMs = 0L
        var hasVideoTrack = false
        var hasAudioTrack = false
        var width: Int? = null
        var height: Int? = null
        var mimeType: String? = null

        try {
            retriever.setDataSource(file.absolutePath)
            containerReadable = true

            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            hasVideoTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                .equals("yes", ignoreCase = true)
            hasAudioTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                .equals("yes", ignoreCase = true)

            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0

            if (rawWidth != null && rawHeight != null) {
                if (rotation == 90 || rotation == 270) {
                    width = rawHeight
                    height = rawWidth
                } else {
                    width = rawWidth
                    height = rawHeight
                }
            }

            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        } catch (_: Exception) {
            containerReadable = false
        } finally {
            runCatching { retriever.release() }
        }

        return validateMediaStats(
            exists = exists,
            readable = readable,
            fileSizeBytes = size,
            durationMs = durationMs,
            hasVideoTrack = hasVideoTrack,
            hasAudioTrack = hasAudioTrack,
            width = width,
            height = height,
            mimeType = mimeType,
            expectVideo = expectVideo,
            requireAudioTrack = requireAudioTrack,
            containerReadable = containerReadable,
            maxBytes = maxBytes,
            maxDurationSeconds = maxDurationSeconds
        )
    }

    companion object {
        const val MAX_REFLECTION_UPLOAD_BYTES = 50L * 1024L * 1024L
        const val MAX_REFLECTION_DURATION_SECONDS = 600
        const val DEFAULT_VIDEO_MIME = "video/mp4"
        const val DEFAULT_AUDIO_MIME = "audio/mp4"

        const val ERROR_FILE_MISSING = "FILE_MISSING"
        const val ERROR_FILE_UNREADABLE = "FILE_UNREADABLE"
        const val ERROR_FILE_EMPTY = "FILE_EMPTY"
        const val ERROR_FILE_TOO_LARGE = "FILE_TOO_LARGE"
        const val ERROR_INVALID_CONTAINER = "INVALID_CONTAINER"
        const val ERROR_INVALID_DURATION = "INVALID_DURATION"
        const val ERROR_DURATION_TOO_LONG = "DURATION_TOO_LONG"
        const val ERROR_MISSING_VIDEO_TRACK = "MISSING_VIDEO_TRACK"
        const val ERROR_MISSING_AUDIO_TRACK = "MISSING_AUDIO_TRACK"
        const val ERROR_INVALID_DIMENSIONS = "INVALID_DIMENSIONS"

        private val ALLOWED_VIDEO_MIMES = setOf(
            "video/mp4",
            "video/quicktime",
            "video/3gpp",
            "video/webm",
            "video/x-m4v"
        )

        private val ALLOWED_AUDIO_MIMES = setOf(
            "audio/mp4",
            "audio/mp4a-latm",
            "audio/m4a",
            "audio/x-m4a",
            "audio/mpeg",
            "audio/aac",
            "audio/ogg",
            "audio/webm",
            "audio/3gpp",
            "video/mp4"
        )

        /** Pure JVM validation helper for media properties extracted by MediaMetadataRetriever or tests. */
        fun validateMediaStats(
            exists: Boolean,
            readable: Boolean,
            fileSizeBytes: Long,
            durationMs: Long,
            hasVideoTrack: Boolean,
            hasAudioTrack: Boolean,
            width: Int?,
            height: Int?,
            mimeType: String?,
            expectVideo: Boolean,
            requireAudioTrack: Boolean = true,
            containerReadable: Boolean = true,
            maxBytes: Long = MAX_REFLECTION_UPLOAD_BYTES,
            maxDurationSeconds: Int = MAX_REFLECTION_DURATION_SECONDS
        ): MediaValidationResult {
            val normalizedMime = mimeType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
                ?: if (expectVideo) DEFAULT_VIDEO_MIME else DEFAULT_AUDIO_MIME

            fun fail(code: String, message: String, computedDurationSec: Int = 0): MediaValidationResult =
                MediaValidationResult(
                    isValid = false,
                    mimeType = normalizedMime,
                    fileSizeBytes = fileSizeBytes,
                    durationSeconds = computedDurationSec,
                    width = width,
                    height = height,
                    hasAudioTrack = hasAudioTrack,
                    hasVideoTrack = hasVideoTrack,
                    errorMessage = message,
                    errorCode = code
                )

            if (!exists) {
                return fail(ERROR_FILE_MISSING, "Recorded media file was not found on this device.")
            }
            if (!readable) {
                return fail(ERROR_FILE_UNREADABLE, "Recorded media file could not be read.")
            }
            if (fileSizeBytes <= 0L) {
                return fail(ERROR_FILE_EMPTY, "Recorded media file is empty.")
            }
            if (fileSizeBytes > maxBytes) {
                val maxMb = maxBytes / (1024L * 1024L)
                return fail(ERROR_FILE_TOO_LARGE, "Recording exceeds the ${maxMb}MB upload limit.")
            }
            if (!containerReadable) {
                return fail(ERROR_INVALID_CONTAINER, "Recorded media container is unreadable or corrupted.")
            }
            if (durationMs <= 0L) {
                return fail(ERROR_INVALID_DURATION, "Recording has zero or invalid duration.")
            }

            val durationSeconds = max(1, ((durationMs + 500L) / 1000L).toInt())
            if (durationMs > maxDurationSeconds * 1000L) {
                return fail(
                    ERROR_DURATION_TOO_LONG,
                    "Recording exceeds the maximum length of ${maxDurationSeconds / 60} minutes.",
                    computedDurationSec = durationSeconds
                )
            }

            if (expectVideo) {
                if (normalizedMime !in ALLOWED_VIDEO_MIMES) {
                    return fail(
                        ERROR_INVALID_CONTAINER,
                        "Unsupported video container format ($normalizedMime).",
                        computedDurationSec = durationSeconds
                    )
                }
                if (!hasVideoTrack) {
                    return fail(
                        ERROR_MISSING_VIDEO_TRACK,
                        "Recording does not contain a valid video track.",
                        computedDurationSec = durationSeconds
                    )
                }
                if (width == null || height == null || width <= 0 || height <= 0) {
                    return fail(
                        ERROR_INVALID_DIMENSIONS,
                        "Video dimensions are invalid or missing.",
                        computedDurationSec = durationSeconds
                    )
                }
                if (requireAudioTrack && !hasAudioTrack) {
                    return fail(
                        ERROR_MISSING_AUDIO_TRACK,
                        "Video recording is missing an audio track.",
                        computedDurationSec = durationSeconds
                    )
                }
            } else {
                if (normalizedMime !in ALLOWED_AUDIO_MIMES) {
                    return fail(
                        ERROR_INVALID_CONTAINER,
                        "Unsupported audio container format ($normalizedMime).",
                        computedDurationSec = durationSeconds
                    )
                }
                if (!hasAudioTrack) {
                    return fail(
                        ERROR_MISSING_AUDIO_TRACK,
                        "Recording does not contain a valid audio track.",
                        computedDurationSec = durationSeconds
                    )
                }
            }

            return MediaValidationResult(
                isValid = true,
                mimeType = if (expectVideo) normalizedMime else if (normalizedMime == "audio/m4a" || normalizedMime == "audio/x-m4a") DEFAULT_AUDIO_MIME else normalizedMime,
                fileSizeBytes = fileSizeBytes,
                durationSeconds = durationSeconds,
                width = width,
                height = height,
                hasAudioTrack = hasAudioTrack,
                hasVideoTrack = hasVideoTrack,
                errorMessage = null,
                errorCode = null
            )
        }
    }
}
