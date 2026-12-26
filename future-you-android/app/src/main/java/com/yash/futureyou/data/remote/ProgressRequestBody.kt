package com.yash.futureyou.data.remote

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Streaming OkHttp [RequestBody] that reads [file] in 32KB chunks and reports real
 * byte-level upload progress without buffering the full file into memory.
 */
class ProgressRequestBody(
    private val file: File,
    private val contentType: MediaType?,
    private val chunkSizeBytes: Int = DEFAULT_CHUNK_SIZE_BYTES,
    private val minPercentDelta: Int = DEFAULT_MIN_PERCENT_DELTA,
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val onProgress: (bytesWritten: Long, totalBytes: Long, percent: Int) -> Unit
) : RequestBody() {

    override fun contentType(): MediaType? = contentType

    override fun contentLength(): Long = file.length()

    override fun isOneShot(): Boolean = false

    override fun writeTo(sink: BufferedSink) {
        val totalBytes = file.length()
        if (totalBytes <= 0L) {
            onProgress(0L, 0L, 100)
            return
        }

        val buffer = ByteArray(chunkSizeBytes.coerceAtLeast(1024))
        var bytesWritten = 0L
        val lastPercent = AtomicInteger(-1)
        val lastEmitMs = AtomicLong(0L)

        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                sink.write(buffer, 0, read)
                bytesWritten += read

                val percent = ((bytesWritten * 100L) / totalBytes).toInt().coerceIn(0, 100)
                val now = clockMs()
                val prevPercent = lastPercent.get()
                val prevEmit = lastEmitMs.get()
                val isFinal = bytesWritten >= totalBytes
                val shouldEmit = prevPercent < 0 ||
                    isFinal ||
                    percent - prevPercent >= minPercentDelta ||
                    now - prevEmit >= minIntervalMs

                if (shouldEmit) {
                    lastPercent.set(percent)
                    lastEmitMs.set(now)
                    onProgress(bytesWritten, totalBytes, percent)
                }
            }
        }

        if (lastPercent.get() < 100) {
            onProgress(bytesWritten, totalBytes, 100)
        }
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE_BYTES = 32 * 1024
        const val DEFAULT_MIN_PERCENT_DELTA = 2
        const val DEFAULT_MIN_INTERVAL_MS = 150L
    }
}
