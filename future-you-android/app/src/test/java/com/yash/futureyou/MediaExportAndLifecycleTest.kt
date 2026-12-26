package com.yash.futureyou

import androidx.work.ListenableWorker
import com.yash.futureyou.data.notifications.NotificationPreferenceReader
import com.yash.futureyou.data.notifications.ReflectionNotificationManager
import com.yash.futureyou.data.remote.ProgressRequestBody
import com.yash.futureyou.data.repository.RecordingSyncWorker
import com.yash.futureyou.data.storage.ExportAction
import com.yash.futureyou.data.storage.MediaExportManager
import com.yash.futureyou.data.storage.MediaValidator
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.ReflectionDisplayState
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.toDisplayState
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Date

class MediaExportAndLifecycleTest {

    @Test
    fun mediaValidatorRejectsInvalidAndAcceptsValidVideoAndAudio() {
        val validVideo = MediaValidator.validateMediaStats(
            exists = true,
            readable = true,
            fileSizeBytes = 2_000_000L,
            durationMs = 15_400L,
            hasVideoTrack = true,
            hasAudioTrack = true,
            width = 1080,
            height = 1920,
            mimeType = "video/mp4",
            expectVideo = true
        )
        assertTrue(validVideo.isValid)
        assertEquals(15, validVideo.durationSeconds)
        assertEquals("video/mp4", validVideo.mimeType)

        val validAudio = MediaValidator.validateMediaStats(
            exists = true,
            readable = true,
            fileSizeBytes = 128_000L,
            durationMs = 8_200L,
            hasVideoTrack = false,
            hasAudioTrack = true,
            width = null,
            height = null,
            mimeType = "audio/m4a",
            expectVideo = false
        )
        assertTrue(validAudio.isValid)
        assertEquals("audio/mp4", validAudio.mimeType)

        assertEquals(
            MediaValidator.ERROR_FILE_MISSING,
            MediaValidator.validateMediaStats(false, false, 0L, 0L, false, false, null, null, null, true).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_FILE_EMPTY,
            MediaValidator.validateMediaStats(true, true, 0L, 0L, false, false, null, null, null, true).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_FILE_TOO_LARGE,
            MediaValidator.validateMediaStats(
                true, true, MediaValidator.MAX_REFLECTION_UPLOAD_BYTES + 1L, 10_000L,
                true, true, 1080, 1920, "video/mp4", true
            ).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_INVALID_CONTAINER,
            MediaValidator.validateMediaStats(
                true, true, 1000L, 10_000L, true, true, 1080, 1920, "video/mp4", true, containerReadable = false
            ).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_DURATION_TOO_LONG,
            MediaValidator.validateMediaStats(
                true, true, 1000L, (MediaValidator.MAX_REFLECTION_DURATION_SECONDS + 1) * 1000L,
                true, true, 1080, 1920, "video/mp4", true
            ).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_MISSING_VIDEO_TRACK,
            MediaValidator.validateMediaStats(
                true, true, 1000L, 5_000L, false, true, 1080, 1920, "video/mp4", true
            ).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_INVALID_DIMENSIONS,
            MediaValidator.validateMediaStats(
                true, true, 1000L, 5_000L, true, true, 0, 1920, "video/mp4", true
            ).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_MISSING_AUDIO_TRACK,
            MediaValidator.validateMediaStats(
                true, true, 1000L, 5_000L, true, false, 1080, 1920, "video/mp4", true, requireAudioTrack = true
            ).errorCode
        )
        assertEquals(
            MediaValidator.ERROR_INVALID_CONTAINER,
            MediaValidator.validateMediaStats(
                true, true, 1000L, 5_000L, true, true, 1080, 1920, "image/jpeg", true
            ).errorCode
        )
    }

    @Test
    fun exportFileNameIsDeterministicMatchesSpecAndGuardsDeletion() {
        val created = Date(1_735_200_000_000L)
        val first = MediaExportManager.buildExportFileName("rec-123", created)
        val retry = MediaExportManager.buildExportFileName("rec-123", created)
        val other = MediaExportManager.buildExportFileName("rec-456", created)

        assertEquals(first, retry)
        assertNotEquals(first, other)
        assertTrue(
            "Filename $first did not match required regex",
            Regex(MediaExportManager.EXPORT_FILE_NAME_REGEX_PATTERN).matches(first)
        )
        assertTrue(MediaExportManager.isOwnedExportFileName(first))
        assertFalse(MediaExportManager.isOwnedExportFileName("IMG_20261226_120000.mp4"))
        assertFalse(MediaExportManager.isOwnedExportFileName("../$first"))
        assertFalse(MediaExportManager.isOwnedExportFileName(null))

        assertTrue(MediaExportManager.hasSufficientStorage(20_000_000L, 5_000_000L))
        assertFalse(MediaExportManager.hasSufficientStorage(12_000_000L, 5_000_000L))

        assertEquals(
            ExportAction.NOT_APPLICABLE,
            MediaExportManager.decideExportAction(false, PublicExportState.NOT_STARTED.name, false, 0L, 100L)
        )
        assertEquals(
            ExportAction.REUSE_EXISTING,
            MediaExportManager.decideExportAction(true, PublicExportState.EXPORTED.name, true, 100L, 100L)
        )
        assertEquals(
            ExportAction.EXPORT_NOW,
            MediaExportManager.decideExportAction(true, PublicExportState.FAILED.name, false, 0L, 100L)
        )
    }

    @Test
    fun progressRequestBodyStreamsInChunksAndEmitsMonotonicProgress() {
        val tmp = File.createTempFile("fy_progress_", ".mp4")
        try {
            val size = 160 * 1024
            tmp.writeBytes(ByteArray(size) { (it % 127).toByte() })

            val percents = mutableListOf<Int>()
            var fakeClock = 0L
            val body = ProgressRequestBody(
                file = tmp,
                contentType = "video/mp4".toMediaType(),
                clockMs = {
                    fakeClock += 200L
                    fakeClock
                }
            ) { _, total, percent ->
                assertEquals(size.toLong(), total)
                percents += percent
            }

            assertFalse(body.isOneShot())
            assertEquals(size.toLong(), body.contentLength())

            val buffer = Buffer()
            body.writeTo(buffer)
            assertEquals(size.toLong(), buffer.size)
            assertTrue(percents.isNotEmpty())
            assertEquals(100, percents.last())
            assertEquals(percents.sorted(), percents)

            // Verify replay works cleanly
            val replayBuffer = Buffer()
            body.writeTo(replayBuffer)
            assertEquals(size.toLong(), replayBuffer.size)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun displayStateMapsAllTenUserFacingStatesAccurately() {
        fun base(sync: String, proc: String = ProcessingState.NOT_SUBMITTED.name) =
            Recording(id = "r", prompt = "p", audioPath = "/a.mp4", durationSeconds = 5, syncStatus = sync, processingState = proc)

        assertEquals(ReflectionDisplayState.SAVED_LOCAL, base(SyncStatus.LOCAL_CAPTURED).toDisplayState())
        assertEquals(ReflectionDisplayState.WAITING_FOR_INTERNET, base(SyncStatus.WAITING_FOR_NETWORK).toDisplayState())
        assertEquals(ReflectionDisplayState.UPLOADING, base(SyncStatus.UPLOADING).toDisplayState())
        assertEquals(ReflectionDisplayState.UPLOAD_COMPLETED, base(SyncStatus.UPLOADED, ProcessingState.AWAITING_UPLOAD.name).toDisplayState())
        assertEquals(ReflectionDisplayState.QUEUED, base(SyncStatus.UPLOADED, ProcessingState.QUEUED.name).toDisplayState())
        assertEquals(ReflectionDisplayState.ANALYZING, base(SyncStatus.PROCESSING, ProcessingState.PROCESSING.name).toDisplayState())
        assertEquals(ReflectionDisplayState.RESULTS_READY, base(SyncStatus.COMPLETED, ProcessingState.COMPLETED.name).toDisplayState())
        assertEquals(ReflectionDisplayState.TEMPORARY_FAILURE, base(SyncStatus.FAILED, ProcessingState.RETRYABLE_FAILURE.name).toDisplayState())
        assertEquals(ReflectionDisplayState.TEMPORARY_FAILURE, base(SyncStatus.UPLOAD_FAILED, ProcessingState.RETRYABLE_FAILURE.name).toDisplayState())
        assertEquals(ReflectionDisplayState.PERMANENT_FAILURE, base(SyncStatus.PERMANENT_FAILURE, ProcessingState.PERMANENT_FAILURE.name).toDisplayState())
        assertEquals(ReflectionDisplayState.AUTH_REQUIRED, base(SyncStatus.AUTH_REQUIRED).toDisplayState())
    }

    @Test
    fun workerClassificationAndNotificationGuardsBehaveSafely() = runTest {
        fun rec(sync: String, lastEvent: String? = null) =
            Recording(id = "w1", prompt = "p", audioPath = "/a.mp4", durationSeconds = 5, syncStatus = sync, lastNotifiedEvent = lastEvent)

        assertEquals(ListenableWorker.Result.success(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.COMPLETED), 0, true, 100L))
        assertEquals(ListenableWorker.Result.success(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.FAILED), 0, true, 100L))
        assertEquals(ListenableWorker.Result.success(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.PERMANENT_FAILURE), 0, true, 100L))
        assertEquals(ListenableWorker.Result.failure(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.AUTH_REQUIRED), 0, true, 100L))
        assertEquals(ListenableWorker.Result.retry(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.WAITING_FOR_NETWORK), 0, true, 100L))
        assertEquals(ListenableWorker.Result.retry(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.UPLOADED), 0, true, 100L))
        assertEquals(ListenableWorker.Result.retry(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.PROCESSING), 0, true, 100L))
        assertEquals(ListenableWorker.Result.retry(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.UPLOAD_FAILED), 0, true, 100L))
        assertEquals(ListenableWorker.Result.failure(), RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.UPLOAD_FAILED), 0, false, 0L))
        assertEquals(
            ListenableWorker.Result.failure(),
            RecordingSyncWorker.classifyWorkerResult(rec(SyncStatus.UPLOAD_FAILED), RecordingSyncWorker.MAX_WORKER_RETRIES, true, 100L)
        )

        // Notification channel routing and gating
        assertEquals(
            ReflectionNotificationManager.CHANNEL_ANALYSIS_READY,
            ReflectionNotificationManager.channelIdForEvent(ReflectionNotificationManager.EVENT_RESULTS_READY)
        )
        assertEquals(
            ReflectionNotificationManager.CHANNEL_STATUS_UPDATES,
            ReflectionNotificationManager.channelIdForEvent(ReflectionNotificationManager.EVENT_UPLOAD_COMPLETED)
        )
        assertEquals(
            ReflectionNotificationManager.CHANNEL_ACTION_REQUIRED,
            ReflectionNotificationManager.channelIdForEvent(ReflectionNotificationManager.EVENT_PERMANENT_FAILURE)
        )
        assertFalse(
            ReflectionNotificationManager.isEventEligibleForRecording(
                rec(SyncStatus.PROCESSING),
                ReflectionNotificationManager.EVENT_RESULTS_READY
            )
        )
        assertTrue(
            ReflectionNotificationManager.isEventEligibleForRecording(
                rec(SyncStatus.COMPLETED),
                ReflectionNotificationManager.EVENT_RESULTS_READY
            )
        )
        assertFalse(
            ReflectionNotificationManager.isEventEligibleForRecording(
                rec(SyncStatus.COMPLETED, lastEvent = ReflectionNotificationManager.EVENT_RESULTS_READY),
                ReflectionNotificationManager.EVENT_RESULTS_READY
            )
        )

        val prefs = object : NotificationPreferenceReader {
            override suspend fun isAnalysisReadyEnabled(): Boolean = true
            override suspend fun isFailureAlertsEnabled(): Boolean = false
            override suspend fun isUploadStatusEnabled(): Boolean = false
        }
        assertTrue(ReflectionNotificationManager.isPreferenceAllowed(ReflectionNotificationManager.EVENT_RESULTS_READY, prefs))
        assertFalse(ReflectionNotificationManager.isPreferenceAllowed(ReflectionNotificationManager.EVENT_UPLOAD_COMPLETED, prefs))
        assertFalse(ReflectionNotificationManager.isPreferenceAllowed(ReflectionNotificationManager.EVENT_AUTH_REQUIRED, prefs))
    }

    @Test
    fun backupRulesExcludePrivateMediaAuthStoreAndWalFiles() {
        val backupXml = File("src/main/res/xml/backup_rules.xml").readText()
        assertTrue(backupXml.contains("<exclude domain=\"file\" path=\"recordings/\""))
        assertTrue(backupXml.contains("<exclude domain=\"file\" path=\"play_takes/\""))
        assertTrue(backupXml.contains("<exclude domain=\"database\" path=\"futureyou.db-shm\""))
        assertTrue(backupXml.contains("<exclude domain=\"database\" path=\"futureyou.db-wal\""))
        assertTrue(backupXml.contains("<exclude domain=\"file\" path=\"datastore/future_you_auth.preferences_pb\""))

        val extractionXml = File("src/main/res/xml/data_extraction_rules.xml").readText()
        val cloudBlock = extractionXml.substringAfter("<cloud-backup>").substringBefore("</cloud-backup>")
        assertTrue(cloudBlock.contains("play_takes/"))
        assertTrue(cloudBlock.contains("recordings/"))
        assertTrue(cloudBlock.contains("futureyou.db-shm"))
        assertTrue(cloudBlock.contains("futureyou.db-wal"))
        assertTrue(cloudBlock.contains("future_you_auth.preferences_pb"))

        val transferBlock = extractionXml.substringAfter("<device-transfer>").substringBefore("</device-transfer>")
        assertTrue(transferBlock.contains("<exclude domain=\"file\" path=\"datastore/future_you_auth.preferences_pb\""))
        assertTrue(transferBlock.contains("<exclude domain=\"database\" path=\"futureyou.db-shm\""))
        assertTrue(transferBlock.contains("<exclude domain=\"database\" path=\"futureyou.db-wal\""))
    }
}
