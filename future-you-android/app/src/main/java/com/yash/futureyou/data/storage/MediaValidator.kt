package com.yash.futureyou.data.storage

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.Log
import com.yash.futureyou.domain.model.AudioSignalStatus
import java.io.File
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

data class PcmStats(
    val rmsDbfs: Float?,
    val peakDbfs: Float?,
    val sampleCount: Int
)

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
    val errorCode: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val frameRate: Float? = null,
    val audioSampleRateHz: Int? = null,
    val audioChannelCount: Int? = null,
    val bitrateBps: Long? = null,
    val audioPeakDbfs: Float? = null,
    val audioRmsDbfs: Float? = null,
    val audioSignalStatus: AudioSignalStatus = AudioSignalStatus.UNKNOWN,
    val verifiedAtMs: Long = 0L
) {
    /**
     * True when an audio track is present AND not classified as silent/noise-floor/capture-error.
     */
    val hasUsableAudio: Boolean
        get() = hasAudioTrack && audioSignalStatus in setOf(
            AudioSignalStatus.USABLE_AUDIO,
            AudioSignalStatus.LOW_LEVEL,
            AudioSignalStatus.UNKNOWN
        )
}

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
        val nowMs = System.currentTimeMillis()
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
                maxDurationSeconds = maxDurationSeconds,
                verifiedAtMs = nowMs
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
        var bitrateBps: Long? = null
        var frameRate: Float? = null
        var sampleRateHz: Int? = null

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
            bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
        } catch (_: Exception) {
            containerReadable = false
        } finally {
            runCatching { retriever.release() }
        }

        // Enrich with exact track codecs/rates/channels via MediaExtractor
        var videoCodec: String? = null
        var audioCodec: String? = null
        var audioChannelCount: Int? = null
        var audioTrackIndex = -1
        var audioFormat: MediaFormat? = null
        if (containerReadable) {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(file.absolutePath)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val trackMime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (trackMime.startsWith("video/") && videoCodec == null) {
                        hasVideoTrack = true
                        videoCodec = trackMime
                        if (frameRate == null && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            frameRate = runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                                .getOrElse { runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrNull() }
                        }
                    } else if (trackMime.startsWith("audio/") && audioCodec == null) {
                        hasAudioTrack = true
                        audioCodec = trackMime
                        audioTrackIndex = i
                        audioFormat = format
                        if (sampleRateHz == null && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRateHz = runCatching { format.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrNull()
                        }
                        if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            audioChannelCount = runCatching { format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrNull()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "MediaExtractor failed for ${file.name}: ${e.message}")
            } finally {
                runCatching { extractor.release() }
            }
        }

        val pcmStats = if (containerReadable && hasAudioTrack && audioTrackIndex >= 0 && audioFormat != null && durationMs > 0L) {
            probeAudioSilenceSampled(file, audioTrackIndex, audioFormat, durationMs)
        } else {
            null
        }
        val audioSignalStatus = classifyAudioSignal(
            hasAudioTrack = hasAudioTrack,
            rmsDbfs = pcmStats?.rmsDbfs,
            peakDbfs = pcmStats?.peakDbfs
        )

        val result = validateMediaStats(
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
            maxDurationSeconds = maxDurationSeconds,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            frameRate = frameRate,
            audioSampleRateHz = sampleRateHz,
            audioChannelCount = audioChannelCount,
            bitrateBps = bitrateBps,
            audioPeakDbfs = pcmStats?.peakDbfs,
            audioRmsDbfs = pcmStats?.rmsDbfs,
            audioSignalStatus = audioSignalStatus,
            verifiedAtMs = nowMs
        )

        Log.i(
            TAG,
            "Validated ${file.name}: valid=${result.isValid} mime=${result.mimeType} " +
                "dur=${result.durationSeconds}s ${result.width}x${result.height}@${result.frameRate} " +
                "vCodec=${result.videoCodec} aCodec=${result.audioCodec} ${result.audioSampleRateHz}Hz/${result.audioChannelCount}ch " +
                "rmsDbfs=${result.audioRmsDbfs} peakDbfs=${result.audioPeakDbfs} audioStatus=${result.audioSignalStatus} " +
                "err=${result.errorCode ?: "none"}"
        )
        return result
    }

    /**
     * Decodes up to 6 short (~0.5s) evenly spaced windows from the audio track using
     * MediaExtractor + MediaCodec to measure real PCM-16 RMS/peak dBFS without decoding
     * the entire file into memory.
     */
    private fun probeAudioSilenceSampled(
        file: File,
        audioTrackIndex: Int,
        audioFormat: MediaFormat,
        durationMs: Long
    ): PcmStats? {
        val codecMime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val durationUs = durationMs * 1000L
        val windowUs = 500_000L
        val windowCount = if (durationMs <= 3_000L) 1 else 6
        val collectedSumSq = DoubleArray(1)
        var totalSamples = 0L
        var peakAbs = 0

        try {
            extractor.setDataSource(file.absolutePath)
            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(codecMime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val startsUs = if (windowCount == 1) {
                listOf(0L)
            } else {
                val usableSpan = (durationUs - windowUs).coerceAtLeast(0L)
                (0 until windowCount).map { idx ->
                    (usableSpan * idx) / (windowCount - 1)
                }
            }

            for (startUs in startsUs) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()
                val endUs = startUs + windowUs
                var sawInputEnd = false
                var iterations = 0
                val maxIterations = 80

                while (iterations < maxIterations) {
                    iterations++
                    if (!sawInputEnd) {
                        val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val sampleSize = extractor.readSampleData(inBuf, 0)
                                val sampleTimeUs = extractor.sampleTime
                                if (sampleSize < 0 || sampleTimeUs > endUs) {
                                    codec.queueInputBuffer(
                                        inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEnd = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size >= 2) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val count = shortBuf.remaining()
                            for (i in 0 until count) {
                                val s = shortBuf.get().toInt()
                                val absVal = abs(s)
                                if (absVal > peakAbs) peakAbs = absVal
                                val d = s.toDouble()
                                collectedSumSq[0] += d * d
                                totalSamples++
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            break
                        }
                    } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEnd) {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio silence probe skipped for ${file.name}: ${e.message}")
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }

        if (totalSamples <= 0L) return null
        val rms = sqrt(collectedSumSq[0] / totalSamples.toDouble())
        val rmsDbfs = amplitudeToDbfs(rms)
        val peakDbfs = amplitudeToDbfs(peakAbs.toDouble())
        return PcmStats(
            rmsDbfs = rmsDbfs,
            peakDbfs = peakDbfs,
            sampleCount = totalSamples.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        )
    }

    companion object {
        private const val TAG = "MediaValidator"
        private const val TIMEOUT_US = 10_000L
        const val MAX_REFLECTION_UPLOAD_BYTES = 50L * 1024L * 1024L
        const val MAX_REFLECTION_DURATION_SECONDS = 600
        const val DEFAULT_VIDEO_MIME = "video/mp4"
        const val DEFAULT_AUDIO_MIME = "audio/mp4"

        const val SILENT_PEAK_THRESHOLD_DBFS = -50f
        const val SILENT_RMS_THRESHOLD_DBFS = -55f
        const val LOW_LEVEL_RMS_THRESHOLD_DBFS = -40f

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

        private fun amplitudeToDbfs(amplitude: Double): Float {
            if (!amplitude.isFinite() || amplitude <= 0.0) return -120f
            val normalized = (amplitude / 32768.0).coerceIn(1e-6, 1.0)
            return (20.0 * log10(normalized)).toFloat()
        }

        /** Pure JVM helper to compute digital dBFS RMS & peak from signed 16-bit PCM samples. */
        fun computePcm16Stats(samples: ShortArray): PcmStats {
            if (samples.isEmpty()) {
                return PcmStats(rmsDbfs = null, peakDbfs = null, sampleCount = 0)
            }
            var sumSq = 0.0
            var peakAbs = 0
            for (sample in samples) {
                val v = sample.toInt()
                val absVal = abs(v)
                if (absVal > peakAbs) peakAbs = absVal
                val d = v.toDouble()
                sumSq += d * d
            }
            val rms = sqrt(sumSq / samples.size.toDouble())
            return PcmStats(
                rmsDbfs = amplitudeToDbfs(rms),
                peakDbfs = amplitudeToDbfs(peakAbs.toDouble()),
                sampleCount = samples.size
            )
        }

        /** Pure JVM classifier distinguishing real speech from silent / electrical noise-floor tracks. */
        fun classifyAudioSignal(
            hasAudioTrack: Boolean,
            rmsDbfs: Float?,
            peakDbfs: Float?
        ): AudioSignalStatus {
            if (!hasAudioTrack) return AudioSignalStatus.NO_AUDIO_TRACK
            if (rmsDbfs == null || peakDbfs == null || !rmsDbfs.isFinite() || !peakDbfs.isFinite()) {
                return AudioSignalStatus.UNKNOWN
            }
            return when {
                peakDbfs < SILENT_PEAK_THRESHOLD_DBFS && rmsDbfs < SILENT_RMS_THRESHOLD_DBFS ->
                    AudioSignalStatus.SILENT_OR_NOISE_FLOOR
                rmsDbfs < LOW_LEVEL_RMS_THRESHOLD_DBFS ->
                    AudioSignalStatus.LOW_LEVEL
                else ->
                    AudioSignalStatus.USABLE_AUDIO
            }
        }

        /** Pure JVM validation helper for media properties extracted by MediaMetadataRetriever/MediaExtractor or tests. */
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
            maxDurationSeconds: Int = MAX_REFLECTION_DURATION_SECONDS,
            videoCodec: String? = null,
            audioCodec: String? = null,
            frameRate: Float? = null,
            audioSampleRateHz: Int? = null,
            audioChannelCount: Int? = null,
            bitrateBps: Long? = null,
            audioPeakDbfs: Float? = null,
            audioRmsDbfs: Float? = null,
            audioSignalStatus: AudioSignalStatus = if (!hasAudioTrack) AudioSignalStatus.NO_AUDIO_TRACK else AudioSignalStatus.UNKNOWN,
            verifiedAtMs: Long = 0L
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
                    errorCode = code,
                    videoCodec = videoCodec,
                    audioCodec = audioCodec,
                    frameRate = frameRate,
                    audioSampleRateHz = audioSampleRateHz,
                    audioChannelCount = audioChannelCount,
                    bitrateBps = bitrateBps,
                    audioPeakDbfs = audioPeakDbfs,
                    audioRmsDbfs = audioRmsDbfs,
                    audioSignalStatus = audioSignalStatus,
                    verifiedAtMs = verifiedAtMs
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
                errorCode = null,
                videoCodec = videoCodec,
                audioCodec = audioCodec,
                frameRate = frameRate,
                audioSampleRateHz = audioSampleRateHz,
                audioChannelCount = audioChannelCount,
                bitrateBps = bitrateBps,
                audioPeakDbfs = audioPeakDbfs,
                audioRmsDbfs = audioRmsDbfs,
                audioSignalStatus = audioSignalStatus,
                verifiedAtMs = verifiedAtMs
            )
        }
    }
}
