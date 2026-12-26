package com.yash.futureyou.data.storage

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

sealed class ExportResult {
    data class Success(
        val publicMediaUri: String,
        val fileName: String,
        val bytesWritten: Long
    ) : ExportResult()

    data class AlreadyExported(
        val publicMediaUri: String,
        val fileName: String
    ) : ExportResult()

    data class Failure(
        val code: String,
        val message: String,
        val retryable: Boolean
    ) : ExportResult()

    data class NotApplicable(val reason: String) : ExportResult()
}

enum class ExportAction {
    REUSE_EXISTING,
    EXPORT_NOW,
    NOT_APPLICABLE
}

@Singleton
class MediaExportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val recordingDao: RecordingDao
) {
    private val lockGuard = Any()
    private val exportLocks = mutableMapOf<String, RefCountedMutex>()

    private class RefCountedMutex(val mutex: Mutex = Mutex(), var refs: Int = 0)

    private suspend fun <T> withRecordingLock(recordingId: String, block: suspend () -> T): T {
        val entry = synchronized(lockGuard) {
            exportLocks.getOrPut(recordingId) { RefCountedMutex() }.also { it.refs += 1 }
        }
        return try {
            entry.mutex.withLock { block() }
        } finally {
            synchronized(lockGuard) {
                entry.refs -= 1
                if (entry.refs <= 0) {
                    exportLocks.remove(recordingId)
                }
            }
        }
    }

    suspend fun exportVideoRecording(recordingId: String): ExportResult = withContext(Dispatchers.IO) {
        withRecordingLock(recordingId) {
            exportVideoRecordingLocked(recordingId)
        }
    }

    private suspend fun exportVideoRecordingLocked(recordingId: String): ExportResult {
        val entity = recordingDao.getByIdOnce(recordingId)
            ?: return ExportResult.Failure(
                code = ERROR_NOT_FOUND,
                message = "Recording no longer exists.",
                retryable = false
            )
        val recording = Recording.fromEntity(entity)
        if (!recording.isVideo) {
            if (recording.publicExportState != PublicExportState.NOT_APPLICABLE.name) {
                recordingDao.updateExportState(
                    id = recording.id,
                    publicExportState = PublicExportState.NOT_APPLICABLE.name,
                    publicMediaUri = null,
                    publicExportFileName = null,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
            return ExportResult.NotApplicable("Audio-only reflections are not exported to Movies/future-you.")
        }

        val sourceFile = File(recording.localMediaPath)
        if (!sourceFile.exists() || !sourceFile.canRead() || sourceFile.length() <= 0L) {
            recordingDao.updateExportState(
                id = recording.id,
                publicExportState = PublicExportState.FAILED.name,
                publicMediaUri = null,
                publicExportFileName = null,
                updatedAtMs = System.currentTimeMillis()
            )
            return ExportResult.Failure(
                code = ERROR_SOURCE_MISSING,
                message = "Private video file is missing or unreadable.",
                retryable = false
            )
        }

        val sourceSize = sourceFile.length()
        val fileName = recording.publicExportFileName
            ?.takeIf { isOwnedExportFileName(it) }
            ?: buildExportFileName(recording.id, recording.createdAt)

        // Reuse existing persisted URI if still readable with valid content.
        val existingUriStr = recording.publicMediaUri
        if (!existingUriStr.isNullOrBlank()) {
            val existingSize = probeUriSize(existingUriStr)
            if (existingSize > 0L && (existingSize == sourceSize || recording.publicExportState == PublicExportState.EXPORTED.name)) {
                recordingDao.updateExportState(
                    id = recording.id,
                    publicExportState = PublicExportState.EXPORTED.name,
                    publicMediaUri = existingUriStr,
                    publicExportFileName = fileName,
                    updatedAtMs = System.currentTimeMillis()
                )
                return ExportResult.AlreadyExported(existingUriStr, fileName)
            }
        }

        val marked = recordingDao.updateExportState(
            id = recording.id,
            publicExportState = PublicExportState.EXPORTING.name,
            publicMediaUri = null,
            publicExportFileName = fileName,
            updatedAtMs = System.currentTimeMillis()
        )
        if (marked == 0) {
            return ExportResult.Failure(
                code = ERROR_NOT_FOUND,
                message = "Recording was deleted before export started.",
                retryable = false
            )
        }

        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportViaMediaStore(sourceFile, sourceSize, fileName, recording.mimeType)
        } else {
            exportViaLegacyExternalStorage(sourceFile, sourceSize, fileName, recording.mimeType)
        }

        val nowMs = System.currentTimeMillis()
        when (result) {
            is ExportResult.Success -> {
                recordingDao.updateExportState(
                    id = recording.id,
                    publicExportState = PublicExportState.EXPORTED.name,
                    publicMediaUri = result.publicMediaUri,
                    publicExportFileName = result.fileName,
                    updatedAtMs = nowMs
                )
            }
            is ExportResult.AlreadyExported -> {
                recordingDao.updateExportState(
                    id = recording.id,
                    publicExportState = PublicExportState.EXPORTED.name,
                    publicMediaUri = result.publicMediaUri,
                    publicExportFileName = result.fileName,
                    updatedAtMs = nowMs
                )
            }
            is ExportResult.Failure -> {
                recordingDao.updateExportState(
                    id = recording.id,
                    publicExportState = PublicExportState.FAILED.name,
                    publicMediaUri = null,
                    publicExportFileName = fileName,
                    updatedAtMs = nowMs
                )
            }
            is ExportResult.NotApplicable -> Unit
        }
        return result
    }

    private fun exportViaMediaStore(
        sourceFile: File,
        sourceSize: Long,
        fileName: String,
        mimeType: String
    ): ExportResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return ExportResult.Failure(ERROR_UNSUPPORTED_API, "MediaStore RELATIVE_PATH requires API 29+.", false)
        }

        val resolver = context.contentResolver
        val existingUri = findExistingMediaStoreEntry(fileName)
        if (existingUri != null) {
            val existingSize = probeUriSize(existingUri.toString())
            if (existingSize > 0L && existingSize == sourceSize) {
                return ExportResult.AlreadyExported(existingUri.toString(), fileName)
            }
        }

        val availableBytes = queryAvailableBytes(Environment.getExternalStorageDirectory())
        if (availableBytes >= 0L && !hasSufficientStorage(availableBytes, sourceSize)) {
            return ExportResult.Failure(
                code = ERROR_INSUFFICIENT_STORAGE,
                message = "Not enough storage space to save a copy in Movies/future-you.",
                retryable = true
            )
        }

        val safeMime = mimeType.takeIf { it.startsWith("video/") } ?: MediaValidator.DEFAULT_VIDEO_MIME
        val nowSec = System.currentTimeMillis() / 1000L
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, safeMime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, EXPORT_RELATIVE_PATH)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
            put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
        }

        val insertedUri: Uri? = try {
            resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        } catch (se: SecurityException) {
            return ExportResult.Failure(ERROR_PERMISSION_DENIED, se.message ?: "MediaStore write denied.", true)
        } catch (ise: IllegalStateException) {
            return ExportResult.Failure(ERROR_MEDIASTORE_ERROR, ise.message ?: "MediaStore unavailable.", true)
        } catch (e: Exception) {
            return ExportResult.Failure(ERROR_MEDIASTORE_ERROR, e.message ?: "Unable to create gallery entry.", true)
        }

        if (insertedUri == null) {
            return ExportResult.Failure(ERROR_MEDIASTORE_ERROR, "MediaStore returned null URI.", true)
        }

        try {
            val outStream = resolver.openOutputStream(insertedUri, "w")
                ?: throw IOException("Unable to open MediaStore output stream.")
            val written = BufferedInputStream(FileInputStream(sourceFile), COPY_BUFFER_BYTES).use { input ->
                BufferedOutputStream(outStream, COPY_BUFFER_BYTES).use { output ->
                    val copied = copyStream(input, output)
                    output.flush()
                    copied
                }
            }
            if (written <= 0L || written != sourceSize) {
                throw IOException("Incomplete copy to Movies/future-you ($written of $sourceSize bytes).")
            }

            val finalizeValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            val updatedRows = resolver.update(insertedUri, finalizeValues, null, null)
            if (updatedRows <= 0) {
                throw IOException("Failed to finalize Movies/future-you gallery entry.")
            }
            return ExportResult.Success(insertedUri.toString(), fileName, written)
        } catch (se: SecurityException) {
            runCatching { resolver.delete(insertedUri, null, null) }
            return ExportResult.Failure(ERROR_PERMISSION_DENIED, se.message ?: "Permission denied while exporting.", true)
        } catch (ioe: IOException) {
            runCatching { resolver.delete(insertedUri, null, null) }
            val isSpace = ioe.message?.contains("ENOSPC", ignoreCase = true) == true ||
                ioe.message?.contains("space", ignoreCase = true) == true
            return ExportResult.Failure(
                code = if (isSpace) ERROR_INSUFFICIENT_STORAGE else ERROR_IO_ERROR,
                message = ioe.message ?: "Failed to copy video to Movies/future-you.",
                retryable = true
            )
        } catch (ise: IllegalStateException) {
            runCatching { resolver.delete(insertedUri, null, null) }
            return ExportResult.Failure(ERROR_MEDIASTORE_ERROR, ise.message ?: "Export interrupted.", true)
        } catch (e: Exception) {
            runCatching { resolver.delete(insertedUri, null, null) }
            return ExportResult.Failure(ERROR_IO_ERROR, e.message ?: "Unexpected export error.", true)
        }
    }

    @Suppress("DEPRECATION")
    private fun exportViaLegacyExternalStorage(
        sourceFile: File,
        sourceSize: Long,
        fileName: String,
        mimeType: String
    ): ExportResult {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return ExportResult.Failure(
                code = ERROR_PERMISSION_DENIED,
                message = "Storage permission is required to save video to Movies/future-you.",
                retryable = true
            )
        }

        val moviesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val exportDir = File(moviesRoot, EXPORT_DIR_NAME)
        if (!exportDir.exists() && !exportDir.mkdirs()) {
            return ExportResult.Failure(
                code = ERROR_IO_ERROR,
                message = "Could not create Movies/future-you directory.",
                retryable = true
            )
        }

        val targetFile = File(exportDir, fileName)
        if (targetFile.exists() && targetFile.length() == sourceSize && sourceSize > 0L) {
            scanLegacyFile(targetFile, mimeType)
            return ExportResult.AlreadyExported(Uri.fromFile(targetFile).toString(), fileName)
        }

        val availableBytes = queryAvailableBytes(exportDir)
        if (availableBytes >= 0L && !hasSufficientStorage(availableBytes, sourceSize)) {
            return ExportResult.Failure(
                code = ERROR_INSUFFICIENT_STORAGE,
                message = "Not enough storage space to save a copy in Movies/future-you.",
                retryable = true
            )
        }

        val tempFile = File(exportDir, ".$fileName.part")
        return try {
            val written = BufferedInputStream(FileInputStream(sourceFile), COPY_BUFFER_BYTES).use { input ->
                BufferedOutputStream(FileOutputStream(tempFile, false), COPY_BUFFER_BYTES).use { output ->
                    val copied = copyStream(input, output)
                    output.flush()
                    copied
                }
            }
            if (written <= 0L || written != sourceSize) {
                throw IOException("Incomplete copy to Movies/future-you ($written of $sourceSize bytes).")
            }
            if (targetFile.exists() && !targetFile.delete()) {
                throw IOException("Could not replace existing incomplete export file.")
            }
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("Could not finalize exported video file.")
            }
            scanLegacyFile(targetFile, mimeType)
            ExportResult.Success(Uri.fromFile(targetFile).toString(), fileName, written)
        } catch (se: SecurityException) {
            runCatching { tempFile.delete() }
            ExportResult.Failure(ERROR_PERMISSION_DENIED, se.message ?: "Storage permission denied.", true)
        } catch (ioe: IOException) {
            runCatching { tempFile.delete() }
            ExportResult.Failure(ERROR_IO_ERROR, ioe.message ?: "Failed to save video to Movies/future-you.", true)
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            ExportResult.Failure(ERROR_IO_ERROR, e.message ?: "Unexpected export error.", true)
        }
    }

    private fun scanLegacyFile(file: File, mimeType: String) {
        val safeMime = mimeType.takeIf { it.startsWith("video/") } ?: MediaValidator.DEFAULT_VIDEO_MIME
        runCatching {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf(safeMime),
                null
            )
        }
    }

    private fun findExistingMediaStoreEntry(fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.IS_PENDING
        )
        val selection =
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND (${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?) AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
        val args = arrayOf(fileName, "$EXPORT_RELATIVE_PATH/", EXPORT_RELATIVE_PATH)
        return runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                    ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun probeUriSize(uriString: String): Long {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return -1L
        return if (uri.scheme == "file") {
            val file = uri.path?.let { File(it) }
            if (file != null && file.exists() && file.canRead()) file.length() else -1L
        } else {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    afd.length.takeIf { it > 0L } ?: afd.createInputStream().use { stream ->
                        var total = 0L
                        val buf = ByteArray(8192)
                        while (true) {
                            val r = stream.read(buf)
                            if (r <= 0) break
                            total += r
                        }
                        total
                    }
                } ?: -1L
            }.getOrDefault(-1L)
        }
    }

    /**
     * Safely deletes a public export ONLY if it matches our owned filename pattern
     * and lives inside `Movies/future-you/`.
     */
    @Suppress("DEPRECATION")
    suspend fun deletePublicExport(publicMediaUri: String?, publicExportFileName: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (publicMediaUri.isNullOrBlank() || !isOwnedExportFileName(publicExportFileName)) {
                return@withContext false
            }
            val uri = runCatching { Uri.parse(publicMediaUri) }.getOrNull() ?: return@withContext false
            when (uri.scheme) {
                "content" -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
                    runCatching {
                        val projection = arrayOf(
                            MediaStore.MediaColumns.DISPLAY_NAME,
                            MediaStore.MediaColumns.RELATIVE_PATH
                        )
                        val owned = context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                            if (!cursor.moveToFirst()) return@use false
                            val displayName = cursor.getString(
                                cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                            )
                            val relPath = cursor.getString(
                                cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                            ).orEmpty().trimEnd('/')
                            displayName == publicExportFileName && relPath == EXPORT_RELATIVE_PATH
                        } ?: false
                        if (!owned) return@runCatching false
                        context.contentResolver.delete(uri, null, null) > 0
                    }.getOrDefault(false)
                }
                "file" -> {
                    runCatching {
                        val file = uri.path?.let { File(it) } ?: return@runCatching false
                        val moviesDir = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                            EXPORT_DIR_NAME
                        ).canonicalPath + File.separator
                        if (file.name != publicExportFileName) return@runCatching false
                        if (!file.canonicalPath.startsWith(moviesDir)) return@runCatching false
                        file.exists() && file.delete()
                    }.getOrDefault(false)
                }
                else -> false
            }
        }

    suspend fun recoverAndRetryPendingExports(userScope: String): Int = withContext(Dispatchers.IO) {
        val pendingStates = listOf(
            PublicExportState.EXPORTING.name,
            PublicExportState.NOT_STARTED.name,
            PublicExportState.FAILED.name
        )
        val candidates = recordingDao.getPendingExportsForScope(userScope, pendingStates)
        var recovered = 0
        for (entity in candidates) {
            val result = exportVideoRecording(entity.id)
            if (result is ExportResult.Success || result is ExportResult.AlreadyExported) {
                recovered += 1
            }
        }
        recovered
    }

    /** Guards private file deletion to app-owned `recordings/` or `play_takes/` directories only. */
    fun isSafePrivateMediaFile(file: File): Boolean = runCatching {
        val canonicalTarget = file.canonicalPath
        val allowedRoots = listOf(
            File(context.filesDir, "recordings").canonicalPath + File.separator,
            File(context.filesDir, "play_takes").canonicalPath + File.separator
        )
        allowedRoots.any { canonicalTarget.startsWith(it) }
    }.getOrDefault(false)

    private fun queryAvailableBytes(path: File): Long = runCatching {
        val probe = if (path.exists()) path else (path.parentFile ?: Environment.getExternalStorageDirectory())
        StatFs(probe.absolutePath).availableBytes
    }.getOrDefault(-1L)

    private fun copyStream(input: BufferedInputStream, output: BufferedOutputStream): Long {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            total += read
        }
        return total
    }

    companion object {
        const val EXPORT_DIR_NAME = "future-you"
        const val EXPORT_RELATIVE_PATH = "Movies/future-you"
        const val EXPORT_FILE_NAME_REGEX_PATTERN = "^reflection_\\d{8}_\\d{6}_[0-9a-f]{6}\\.mp4$"
        const val COPY_BUFFER_BYTES = 64 * 1024
        const val DEFAULT_STORAGE_HEADROOM_BYTES = 10L * 1024L * 1024L

        const val ERROR_NOT_FOUND = "NOT_FOUND"
        const val ERROR_SOURCE_MISSING = "SOURCE_MISSING"
        const val ERROR_PERMISSION_DENIED = "PERMISSION_DENIED"
        const val ERROR_INSUFFICIENT_STORAGE = "INSUFFICIENT_STORAGE"
        const val ERROR_MEDIASTORE_ERROR = "MEDIASTORE_ERROR"
        const val ERROR_IO_ERROR = "IO_ERROR"
        const val ERROR_UNSUPPORTED_API = "UNSUPPORTED_API"

        private val EXPORT_FILE_NAME_REGEX = Regex(EXPORT_FILE_NAME_REGEX_PATTERN)

        /**
         * Deterministic export filename so retries reuse the same target name and never duplicate:
         * `reflection_YYYYMMDD_HHmmss_<6-hex-sha256-prefix>.mp4`.
         */
        fun buildExportFileName(recordingId: String, createdAt: Date): String {
            val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val stamp = formatter.format(createdAt)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(recordingId.toByteArray(Charsets.UTF_8))
            val shortId = buildString(6) {
                for (i in 0 until 3) {
                    append(String.format(Locale.US, "%02x", digest[i].toInt() and 0xFF))
                }
            }
            return "reflection_${stamp}_${shortId}.mp4"
        }

        fun isOwnedExportFileName(fileName: String?): Boolean =
            fileName != null && EXPORT_FILE_NAME_REGEX.matches(fileName)

        fun hasSufficientStorage(
            availableBytes: Long,
            requiredBytes: Long,
            headroomBytes: Long = DEFAULT_STORAGE_HEADROOM_BYTES
        ): Boolean = requiredBytes > 0L && availableBytes >= requiredBytes + headroomBytes

        fun decideExportAction(
            isVideo: Boolean,
            existingPublicState: String,
            existingUriReadable: Boolean,
            existingUriSize: Long,
            sourceSize: Long
        ): ExportAction {
            if (!isVideo) return ExportAction.NOT_APPLICABLE
            if (existingUriReadable && existingUriSize > 0L &&
                (existingUriSize == sourceSize || existingPublicState == PublicExportState.EXPORTED.name)
            ) {
                return ExportAction.REUSE_EXISTING
            }
            return ExportAction.EXPORT_NOW
        }
    }
}
