package com.yash.futureyou

import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.ReflectionDisplayState
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.toDisplayState
import com.yash.futureyou.presentation.extractDeepLinkRecordingId
import com.yash.futureyou.presentation.validateDeepLinkRecordingId
import com.yash.futureyou.presentation.viewmodel.ParsedReflectionAnalysis
import com.yash.futureyou.presentation.viewmodel.PreviousReflectionComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AnalysisAndDisplayStateTest {

    @Test
    fun toDisplayStateCoversAllTenTruthfulStatesAndRealUploadProgress() {
        fun rec(
            syncStatus: String,
            processingState: String = ProcessingState.NOT_SUBMITTED.name,
            progress: Int? = null
        ) = Recording(
            id = "rec-state",
            prompt = "Prompt",
            audioPath = "/tmp/sample.mp4",
            durationSeconds = 30,
            syncStatus = syncStatus,
            processingState = processingState,
            uploadProgressPercent = progress
        )

        assertEquals(
            ReflectionDisplayState.SAVED_LOCAL,
            rec(SyncStatus.LOCAL_CAPTURED).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.WAITING_FOR_INTERNET,
            rec(SyncStatus.WAITING_FOR_NETWORK).toDisplayState()
        )
        val uploading = rec(SyncStatus.UPLOADING, progress = 42)
        assertEquals(ReflectionDisplayState.UPLOADING, uploading.toDisplayState())
        assertEquals(42, uploading.uploadProgressPercent)

        assertEquals(
            ReflectionDisplayState.UPLOAD_COMPLETED,
            rec(SyncStatus.UPLOADED, ProcessingState.AWAITING_UPLOAD.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.QUEUED,
            rec(SyncStatus.UPLOADED, ProcessingState.QUEUED.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.ANALYZING,
            rec(SyncStatus.PROCESSING, ProcessingState.PROCESSING.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.RESULTS_READY,
            rec(SyncStatus.COMPLETED, ProcessingState.COMPLETED.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.TEMPORARY_FAILURE,
            rec(SyncStatus.UPLOAD_FAILED, ProcessingState.RETRYABLE_FAILURE.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.TEMPORARY_FAILURE,
            rec(SyncStatus.FAILED, ProcessingState.RETRYABLE_FAILURE.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.PERMANENT_FAILURE,
            rec(SyncStatus.PERMANENT_FAILURE, ProcessingState.PERMANENT_FAILURE.name).toDisplayState()
        )
        assertEquals(
            ReflectionDisplayState.AUTH_REQUIRED,
            rec(SyncStatus.AUTH_REQUIRED).toDisplayState()
        )
    }

    @Test
    fun parsedReflectionAnalysisReadsFullV3JsonWithUnitsAndHonestLabels() {
        val json = """
            {
              "analysisVersion": "3.0",
              "playbackUrl": "https://cdn.example.test/video.mp4",
              "sentimentLabel": "Positive",
              "sentimentSource": "vocal_tone_should_be_ignored",
              "units": {
                "rmsDbfs": "dBFS",
                "gesture_activity": "shoulder_widths/s"
              },
              "unavailableReasons": {
                "confidence": "No pose landmarks visible"
              },
              "audio": {
                "pitchMeanHz": 162.4,
                "pitchMedianHz": 158.0,
                "pitchStdHz": 24.5,
                "pitchRangeHz": 95.2,
                "hnrDb": 18.7,
                "rmsDbfs": -19.3,
                "speechRmsDbfs": -15.8,
                "gainNote": "Energy is mic-gain relative dBFS, not dB SPL."
              },
              "speech": {
                "pauseCount": 4,
                "pauseRatioPercent": 12.5,
                "avgPauseDurationSec": 0.72,
                "maxPauseDurationSec": 1.45,
                "fillerPerMinute": 2.4
              },
              "video": {
                "faceVisibilityPercent": 96.5,
                "bodyVisibilityPercent": 82.0,
                "postureScore": 0.88,
                "shoulderAlignmentScore": 91.0,
                "headPosition": "centered",
                "framingScore": 85.0,
                "gestureActivity": 0.34,
                "lightingWarning": "slightly dim",
                "occlusionWarning": false,
                "landmarkConfidence": 0.92
              },
              "language": {
                "sentenceCount": 6,
                "avgSentenceLengthWords": 13.5,
                "lexicalDiversityTtr": 0.64,
                "responseRelevance": 0.79,
                "experimentalCoherenceScore": 0.71
              },
              "fusion": {
                "multimodalConsistency": 0.83,
                "modalityCoveragePercent": 100.0,
                "observationNote": "Experimental non-diagnostic dispersion metric."
              },
              "wordTimestamps": [
                { "word": "Hello", "start": 0.2, "end": 0.6, "confidence": 0.98 },
                { "word": "team", "start": 0.65, "end": 0.95 }
              ],
              "timeline": [
                { "timeLabel": "0-5s", "startSec": 0, "wpm": 132, "avgRms": -18.2, "postureLabel": "upright" },
                { "timeLabel": "5-10s", "startSec": 5, "wpm": null, "avgRms": -20.0 }
              ]
            }
        """.trimIndent()

        val parsed = ParsedReflectionAnalysis.fromJson(json)
        assertEquals("3.0", parsed.analysisVersion)
        assertEquals("dBFS", parsed.units["rmsDbfs"])
        assertEquals("shoulder_widths/s", parsed.units["gesture_activity"])
        assertEquals("No pose landmarks visible", parsed.unavailableReasons["confidence"])
        assertEquals("https://cdn.example.test/video.mp4", parsed.playbackUrl)

        assertEquals(4, parsed.pauseCount)
        assertEquals(12.5f, parsed.pauseRatioPercent!!, 0.01f)
        assertEquals(0.72f, parsed.avgPauseDurationSec!!, 0.01f)
        assertEquals(1.45f, parsed.maxPauseDurationSec!!, 0.01f)
        assertEquals(2.4f, parsed.fillerPerMinute!!, 0.01f)

        assertEquals(162.4f, parsed.pitchMeanHz!!, 0.01f)
        assertEquals(158.0f, parsed.pitchMedianHz!!, 0.01f)
        assertEquals(24.5f, parsed.pitchStdHz!!, 0.01f)
        assertEquals(95.2f, parsed.pitchRangeHz!!, 0.01f)
        assertEquals(18.7f, parsed.hnrDb!!, 0.01f)
        assertEquals(-19.3f, parsed.rmsDbfs!!, 0.01f)
        assertEquals(-15.8f, parsed.speechRmsDbfs!!, 0.01f)

        assertEquals(96.5f, parsed.faceVisibilityPercent!!, 0.01f)
        assertEquals(82.0f, parsed.bodyVisibilityPercent!!, 0.01f)
        assertEquals(0.88f, parsed.postureScore!!, 0.01f)
        assertEquals(91.0f, parsed.shoulderAlignmentScore!!, 0.01f)
        assertEquals("centered", parsed.headPosition)
        assertEquals(85.0f, parsed.framingScore!!, 0.01f)
        assertEquals(0.34f, parsed.gestureActivity!!, 0.01f)
        assertEquals("slightly dim", parsed.lightingWarning)
        assertEquals(false, parsed.occlusionWarning)
        assertEquals(0.92f, parsed.landmarkConfidence!!, 0.01f)

        // Honesty rule: sentiment source is ALWAYS text_sentiment
        assertEquals("Positive", parsed.sentimentLabel)
        assertEquals(ParsedReflectionAnalysis.TEXT_SENTIMENT_SOURCE, parsed.sentimentSource)
        assertEquals(6, parsed.sentenceCount)
        assertEquals(13.5f, parsed.avgSentenceLengthWords!!, 0.01f)
        assertEquals(0.64f, parsed.lexicalDiversityTtr!!, 0.01f)
        assertEquals(0.79f, parsed.responseRelevance!!, 0.01f)
        assertEquals(0.71f, parsed.experimentalCoherenceScore!!, 0.01f)
        assertEquals(0.83f, parsed.multimodalConsistency!!, 0.01f)
        assertEquals(100.0f, parsed.modalityCoveragePercent!!, 0.01f)

        assertEquals(2, parsed.wordTimestamps.size)
        assertEquals("Hello", parsed.wordTimestamps[0].word)
        assertEquals(0.2f, parsed.wordTimestamps[0].startSec, 0.001f)
        assertEquals(2, parsed.timeline.size)
        assertEquals(1, parsed.reliableWpmBuckets.size)
        assertEquals(132f, parsed.reliableWpmBuckets[0].wpm!!, 0.01f)
        assertTrue(parsed.analysisNotes.any { it.contains("dBFS", ignoreCase = true) })
        assertTrue(parsed.analysisNotes.any { it.contains("non-diagnostic", ignoreCase = true) })
    }

    @Test
    fun parsedReflectionAnalysisHandlesPartialLegacyMalformedAndNullsWithoutZeroing() {
        val partialJson = """
            {
              "analysis_version": "2.0",
              "audio": { "rms_dbfs": null, "pitch_mean_hz": null },
              "speech": { "pause_count": null },
              "video": { "body_visibility_ratio": 0.5 },
              "sentiment": { "score": "Unavailable" }
            }
        """.trimIndent()

        val partial = ParsedReflectionAnalysis.fromJson(partialJson)
        assertEquals("2.0", partial.analysisVersion)
        assertNull(partial.rmsDbfs)
        assertNull(partial.pitchMeanHz)
        assertNull(partial.pauseCount)
        assertEquals(50.0f, partial.bodyVisibilityPercent!!, 0.01f)
        assertNull(partial.sentimentLabel)
        assertNull(partial.sentimentSource)
        assertFalse(partial.hasAnyAcousticMetric)

        val malformed = ParsedReflectionAnalysis.fromJson("{broken json")
        assertNull(malformed.analysisVersion)
        assertTrue(malformed.timeline.isEmpty())
        assertTrue(malformed.wordTimestamps.isEmpty())

        val arrayRoot = ParsedReflectionAnalysis.fromJson("[1, 2, 3]")
        assertNull(arrayRoot.analysisVersion)

        val blank = ParsedReflectionAnalysis.fromJson("")
        assertNull(blank.analysisVersion)
        assertNull(ParsedReflectionAnalysis.fromJson(null).pitchMeanHz)
    }

    @Test
    fun previousReflectionComparisonComputesTruthfulDeltasAndRespectsScope() {
        val otherAccount = Recording(
            id = "other-user",
            userScope = "user-B",
            prompt = "Other",
            audioPath = "/tmp/o.mp4",
            durationSeconds = 40,
            syncStatus = SyncStatus.COMPLETED,
            overallScore = 99,
            wordsPerMinute = 150f,
            fillerWordsCount = 0,
            createdAt = Date(2_000L)
        )
        val prevComplete = Recording(
            id = "prev-1",
            userScope = "user-A",
            prompt = "Prev",
            audioPath = "/tmp/p1.mp4",
            durationSeconds = 45,
            syncStatus = SyncStatus.COMPLETED,
            overallScore = 70,
            wordsPerMinute = 120f,
            fillerWordsCount = 5,
            createdAt = Date(1_000L)
        )
        val current = Recording(
            id = "curr",
            userScope = "user-A",
            prompt = "Curr",
            audioPath = "/tmp/c.mp4",
            durationSeconds = 50,
            syncStatus = SyncStatus.COMPLETED,
            overallScore = 82,
            wordsPerMinute = 135f,
            fillerWordsCount = 2,
            createdAt = Date(3_000L)
        )

        val cmp = PreviousReflectionComparison.compute(current, listOf(otherAccount, prevComplete, current))
        assertNotNull(cmp)
        assertEquals("prev-1", cmp!!.previousId)
        assertEquals(12, cmp.scoreDelta)
        assertEquals(15f, cmp.wpmDelta!!, 0.01f)
        assertEquals(-3, cmp.fillersDelta)

        // Missing score on previous leaves scoreDelta null (never 82 - 0!)
        val prevNoScore = prevComplete.copy(id = "prev-null", overallScore = null, createdAt = Date(2_500L))
        val cmpNull = PreviousReflectionComparison.compute(current, listOf(prevNoScore, current))
        assertNotNull(cmpNull)
        assertNull(cmpNull!!.scoreDelta)
        assertEquals(15f, cmpNull.wpmDelta!!, 0.01f)

        // Incomplete current reflection yields null comparison
        val pendingCurrent = current.copy(syncStatus = SyncStatus.PROCESSING)
        assertNull(PreviousReflectionComparison.compute(pendingCurrent, listOf(prevComplete, pendingCurrent)))
    }

    @Test
    fun deepLinkRecordingIdValidationRejectsUnsafeInputs() {
        assertEquals("abc_123-XYZ.01", validateDeepLinkRecordingId("abc_123-XYZ.01"))
        assertEquals(
            "a".repeat(128),
            validateDeepLinkRecordingId("a".repeat(128))
        )
        assertNull(validateDeepLinkRecordingId(null))
        assertNull(validateDeepLinkRecordingId(""))
        assertNull(validateDeepLinkRecordingId("   "))
        assertNull(validateDeepLinkRecordingId("a".repeat(129)))
        assertNull(validateDeepLinkRecordingId("../secret"))
        assertNull(validateDeepLinkRecordingId(".."))
        assertNull(validateDeepLinkRecordingId("rec/sub"))
        assertNull(validateDeepLinkRecordingId("rec?x=1"))
        assertNull(validateDeepLinkRecordingId("rec with space"))

        assertEquals(
            "rec-42",
            extractDeepLinkRecordingId("futureyou", "analysis", listOf("rec-42"), null)
        )
        assertEquals(
            "rec-99",
            extractDeepLinkRecordingId("https", "example.com", listOf("bad"), "rec-99")
        )
        assertNull(
            extractDeepLinkRecordingId("futureyou", "analysis", listOf("a", "b"), null)
        )
    }
}
