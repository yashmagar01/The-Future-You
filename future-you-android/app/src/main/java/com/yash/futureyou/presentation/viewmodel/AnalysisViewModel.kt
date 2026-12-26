package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.data.storage.ExportResult
import com.yash.futureyou.data.storage.MediaExportManager
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

data class WordTimestampUi(
    val word: String,
    val startSec: Float,
    val endSec: Float? = null,
    val confidence: Float? = null
)

data class TimelineBucketUi(
    val timeLabel: String,
    val startSec: Float? = null,
    val wpm: Float? = null,
    val avgRms: Float? = null,
    val postureLabel: String? = null
)

data class PillarContributionUi(
    val pillar: String,
    val label: String,
    val weight: Float? = null,
    val normalizedWeight: Float? = null,
    val score: Float? = null,
    val included: Boolean = false,
    val reason: String? = null
)

data class EvidenceCoverageUi(
    val level: String? = null,
    val availablePillars: Int? = null,
    val totalPillars: Int? = null,
    val availableWeight: Float? = null,
    val totalWeight: Float? = null,
    val ratioPercent: Float? = null,
    val summary: String? = null
)

data class MediaInfoUi(
    val container: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val frameRate: Float? = null,
    val audioSampleRateHz: Int? = null,
    val audioChannelCount: Int? = null,
    val bitrateBps: Long? = null
)

data class PreviousReflectionComparison(
    val previousId: String,
    val previousDateMs: Long,
    val previousScore: Int? = null,
    val scoreDelta: Int? = null,
    val previousWpm: Float? = null,
    val wpmDelta: Float? = null,
    val previousFillers: Int? = null,
    val fillersDelta: Int? = null
) {
    companion object {
        private fun majorVersion(v: String?): String? {
            if (v.isNullOrBlank()) return null
            val cleaned = v.trim().removePrefix("v").removePrefix("V")
            return cleaned.substringBefore('.').takeIf { it.isNotBlank() }
        }

        fun compute(current: Recording, allForScope: List<Recording>): PreviousReflectionComparison? {
            if (current.syncStatus != SyncStatus.COMPLETED) return null
            val curMajor = majorVersion(current.analysisVersion)
            val previous = allForScope
                .asSequence()
                .filter { candidate ->
                    val candMajor = majorVersion(candidate.analysisVersion)
                    val versionCompatible = curMajor == null || candMajor == null || curMajor == candMajor
                    candidate.id != current.id &&
                        candidate.userScope == current.userScope &&
                        candidate.syncStatus == SyncStatus.COMPLETED &&
                        versionCompatible &&
                        candidate.createdAt.time <= current.createdAt.time &&
                        (candidate.overallScore != null || candidate.wordsPerMinute > 0f)
                }
                .sortedWith(
                    compareByDescending<Recording> { it.createdAt.time }
                        .thenByDescending { it.id }
                )
                .firstOrNull()
                ?: return null

            val scoreDelta = if (current.overallScore != null && previous.overallScore != null) {
                current.overallScore - previous.overallScore
            } else {
                null
            }
            val wpmDelta = if (current.wordsPerMinute > 0f && previous.wordsPerMinute > 0f) {
                current.wordsPerMinute - previous.wordsPerMinute
            } else {
                null
            }
            val fillersDelta = current.fillerWordsCount - previous.fillerWordsCount

            return PreviousReflectionComparison(
                previousId = previous.id,
                previousDateMs = previous.createdAt.time,
                previousScore = previous.overallScore,
                scoreDelta = scoreDelta,
                previousWpm = previous.wordsPerMinute.takeIf { it > 0f },
                wpmDelta = wpmDelta,
                previousFillers = previous.fillerWordsCount,
                fillersDelta = fillersDelta
            )
        }
    }
}

data class ParsedReflectionAnalysis(
    val analysisVersion: String? = null,
    val units: Map<String, String> = emptyMap(),
    val unavailableReasons: Map<String, String> = emptyMap(),
    val wordTimestamps: List<WordTimestampUi> = emptyList(),
    val timeline: List<TimelineBucketUi> = emptyList(),
    val pauseCount: Int? = null,
    val pauseRatioPercent: Float? = null,
    val avgPauseDurationSec: Float? = null,
    val maxPauseDurationSec: Float? = null,
    val fillerPerMinute: Float? = null,
    val pitchMeanHz: Float? = null,
    val pitchMedianHz: Float? = null,
    val pitchStdHz: Float? = null,
    val pitchRangeHz: Float? = null,
    val hnrDb: Float? = null,
    val rmsDbfs: Float? = null,
    val speechRmsDbfs: Float? = null,
    val faceVisibilityPercent: Float? = null,
    val bodyVisibilityPercent: Float? = null,
    val postureScore: Float? = null,
    val shoulderAlignmentScore: Float? = null,
    val headPosition: String? = null,
    val framingScore: Float? = null,
    val gestureActivity: Float? = null,
    val lightingWarning: String? = null,
    val occlusionWarning: Boolean? = null,
    val landmarkConfidence: Float? = null,
    val sentimentLabel: String? = null,
    val sentimentSource: String? = null,
    val sentenceCount: Int? = null,
    val avgSentenceLengthWords: Float? = null,
    val lexicalDiversityTtr: Float? = null,
    val responseRelevance: Float? = null,
    val experimentalCoherenceScore: Float? = null,
    val multimodalConsistency: Float? = null,
    val modalityCoveragePercent: Float? = null,
    val observationNote: String? = null,
    val playbackUrl: String? = null,
    val analysisNotes: List<String> = emptyList(),
    // v4.0 evidence-backed fields
    val audioSignalQuality: String? = null,
    val peakDbfs: Float? = null,
    val noiseFloorDbfs: Float? = null,
    val snrDb: Float? = null,
    val clippingRatio: Float? = null,
    val evidenceCoverage: EvidenceCoverageUi? = null,
    val pillarContributions: List<PillarContributionUi> = emptyList(),
    val mediaInfo: MediaInfoUi? = null,
    val extractionDiagnostics: Map<String, String> = emptyMap()
) {
    val isAudioNonUsable: Boolean
        get() = audioSignalQuality in setOf("silent", "noise_floor", "no_stream", "missing_audio")

    val reliableWpmBuckets: List<TimelineBucketUi>
        get() = timeline.filter { it.wpm != null && it.wpm.isFinite() && it.wpm > 0f }

    val hasAnyPauseMetric: Boolean
        get() = pauseCount != null ||
            pauseRatioPercent != null ||
            avgPauseDurationSec != null ||
            maxPauseDurationSec != null

    val hasAnyVisualMetric: Boolean
        get() = bodyVisibilityPercent != null ||
            faceVisibilityPercent != null ||
            postureScore != null ||
            shoulderAlignmentScore != null ||
            headPosition != null ||
            framingScore != null ||
            gestureActivity != null ||
            lightingWarning != null ||
            occlusionWarning != null ||
            landmarkConfidence != null

    val hasAnyAcousticMetric: Boolean
        get() = pitchMeanHz != null ||
            pitchMedianHz != null ||
            pitchStdHz != null ||
            pitchRangeHz != null ||
            hnrDb != null ||
            rmsDbfs != null ||
            speechRmsDbfs != null

    val hasAnyLanguageMetric: Boolean
        get() = sentimentLabel != null ||
            sentenceCount != null ||
            avgSentenceLengthWords != null ||
            lexicalDiversityTtr != null ||
            responseRelevance != null ||
            experimentalCoherenceScore != null ||
            multimodalConsistency != null ||
            modalityCoveragePercent != null

    companion object {
        const val TEXT_SENTIMENT_SOURCE = "text_sentiment"

        fun fromJson(rawJson: String?): ParsedReflectionAnalysis {
            if (rawJson.isNullOrBlank()) return ParsedReflectionAnalysis()
            val root = runCatching {
                val parsed = JsonParser.parseString(rawJson)
                if (parsed.isJsonObject) parsed.asJsonObject else null
            }.getOrNull() ?: return ParsedReflectionAnalysis()

            val audio = root.obj("audio")
            val speech = root.obj("speech")
            val video = root.obj("video")
            val language = root.obj("language")
            val fusion = root.obj("fusion")
            val metrics = root.obj("metrics")
            val sentimentObj = root.obj("sentiment")
            val scoringModel = root.obj("scoring_model") ?: root.obj("scoringModel")
            val audioDiag = root.obj("audioSignalDiagnostics") ?: root.obj("audio_signal_diagnostics")
            val evidenceObj = root.obj("evidenceCoverage") ?: root.obj("evidence_coverage")
            val mediaObj = root.obj("mediaInfo") ?: root.obj("media_info")
            val extractionObj = root.obj("extractionDiagnostics") ?: root.obj("extraction_diagnostics")

            val units = buildStringMap(root.obj("units"))
            val unavailableReasons = buildStringMap(
                root.obj("unavailableReasons") ?: root.obj("unavailable_reasons")
            )

            val rawSentiment = firstNonBlank(
                root.str("sentimentLabel"),
                root.str("sentiment_label"),
                language?.str("sentimentLabel"),
                language?.str("sentiment_label"),
                sentimentObj?.str("score"),
                sentimentObj?.str("label"),
                metrics?.str("sentimentLabel"),
                metrics?.str("sentiment_label")
            )?.takeUnless { it.equals("unavailable", ignoreCase = true) }

            val notes = linkedSetOf<String>()
            audio?.str("gainNote")?.let(notes::add)
            audio?.str("gain_note")?.let(notes::add)
            language?.str("metricNote")?.let(notes::add)
            language?.str("metric_note")?.let(notes::add)
            fusion?.str("observationNote")?.let(notes::add)
            fusion?.str("observation_note")?.let(notes::add)
            root.str("observationNote")?.let(notes::add)
            root.str("observation_note")?.let(notes::add)
            scoringModel?.arr("notes")?.forEach { el ->
                el.asSafeString()?.let(notes::add)
            }
            root.arr("analysisNotes")?.forEach { el ->
                el.asSafeString()?.let(notes::add)
            }
            root.arr("analysis_notes")?.forEach { el ->
                el.asSafeString()?.let(notes::add)
            }

            val wordTimestamps = parseWordTimestamps(
                root.arr("wordTimestamps")
                    ?: root.arr("word_timestamps")
                    ?: speech?.arr("wordTimestamps")
                    ?: speech?.arr("word_timestamps")
            )

            val timeline = parseTimeline(
                root.arr("timeline")
                    ?: speech?.arr("timeline")
                    ?: metrics?.arr("timeline")
            )

            val bodyVisPercent = firstFloat(
                video?.float("bodyVisibilityPercent"),
                video?.float("body_visibility_percent"),
                video?.float("bodyVisibilityRatio")?.let { it * 100f },
                video?.float("body_visibility_ratio")?.let { it * 100f },
                metrics?.float("bodyVisibilityPercent"),
                metrics?.float("body_visibility_percent")
            )

            val faceVisPercent = firstFloat(
                video?.float("faceVisibilityPercent"),
                video?.float("face_visibility_percent"),
                video?.float("faceVisibilityRatio")?.let { it * 100f },
                video?.float("face_visibility_ratio")?.let { it * 100f },
                metrics?.float("faceVisibilityPercent"),
                metrics?.float("face_visibility_percent")
            )

            val observationNote = firstNonBlank(
                fusion?.str("observationNote"),
                fusion?.str("observation_note"),
                root.str("observationNote"),
                root.str("observation_note")
            )

            return ParsedReflectionAnalysis(
                analysisVersion = firstNonBlank(
                    root.str("analysisVersion"),
                    root.str("analysis_version"),
                    scoringModel?.str("version")
                ),
                units = units,
                unavailableReasons = unavailableReasons,
                wordTimestamps = wordTimestamps,
                timeline = timeline,
                pauseCount = firstInt(
                    speech?.int("pauseCount"),
                    speech?.int("pause_count"),
                    audio?.int("pauseCount"),
                    audio?.int("pause_count"),
                    metrics?.int("pauseCount"),
                    metrics?.int("pause_count"),
                    root.int("pauseCount"),
                    root.int("pause_count")
                ),
                pauseRatioPercent = firstFloat(
                    speech?.float("pauseRatioPercent"),
                    speech?.float("pause_ratio_percent"),
                    audio?.float("pauseRatioPercent"),
                    audio?.float("pause_ratio_percent"),
                    metrics?.float("pauseRatioPercent"),
                    metrics?.float("pause_ratio_percent"),
                    root.float("pauseRatioPercent"),
                    root.float("pause_ratio_percent")
                ),
                avgPauseDurationSec = firstFloat(
                    speech?.float("avgPauseDurationSec"),
                    speech?.float("avg_pause_duration_sec"),
                    audio?.float("avgPauseDurationSec"),
                    audio?.float("avg_pause_duration_sec"),
                    metrics?.float("avgPauseDurationSec"),
                    metrics?.float("avg_pause_duration_sec")
                ),
                maxPauseDurationSec = firstFloat(
                    speech?.float("maxPauseDurationSec"),
                    speech?.float("max_pause_duration_sec"),
                    audio?.float("maxPauseDurationSec"),
                    audio?.float("max_pause_duration_sec"),
                    metrics?.float("maxPauseDurationSec"),
                    metrics?.float("max_pause_duration_sec")
                ),
                fillerPerMinute = firstFloat(
                    speech?.float("fillerPerMinute"),
                    speech?.float("filler_per_minute"),
                    metrics?.float("fillerPerMinute"),
                    metrics?.float("filler_per_minute"),
                    root.float("fillerPerMinute"),
                    root.float("filler_per_minute")
                ),
                pitchMeanHz = firstFloat(
                    audio?.float("pitchMeanHz"),
                    audio?.float("pitch_mean_hz"),
                    metrics?.float("pitchMeanHz"),
                    metrics?.float("pitch_mean_hz")
                ),
                pitchMedianHz = firstFloat(
                    audio?.float("pitchMedianHz"),
                    audio?.float("pitch_median_hz"),
                    metrics?.float("pitchMedianHz"),
                    metrics?.float("pitch_median_hz")
                ),
                pitchStdHz = firstFloat(
                    audio?.float("pitchStdHz"),
                    audio?.float("pitch_std_hz"),
                    metrics?.float("pitchStdHz"),
                    metrics?.float("pitch_std_hz")
                ),
                pitchRangeHz = firstFloat(
                    audio?.float("pitchRangeHz"),
                    audio?.float("pitch_range_hz"),
                    metrics?.float("pitchRangeHz"),
                    metrics?.float("pitch_range_hz")
                ),
                hnrDb = firstFloat(
                    audio?.float("hnrDb"),
                    audio?.float("hnr_db"),
                    audio?.float("hnrMean"),
                    audio?.float("hnr_mean"),
                    metrics?.float("hnrDb"),
                    metrics?.float("hnr_db")
                ),
                rmsDbfs = firstFloat(
                    audio?.float("rmsDbfs"),
                    audio?.float("rms_dbfs"),
                    metrics?.float("rmsDbfs"),
                    metrics?.float("rms_dbfs")
                ),
                speechRmsDbfs = firstFloat(
                    audio?.float("speechRmsDbfs"),
                    audio?.float("speech_rms_dbfs"),
                    metrics?.float("speechRmsDbfs"),
                    metrics?.float("speech_rms_dbfs")
                ),
                faceVisibilityPercent = faceVisPercent,
                bodyVisibilityPercent = bodyVisPercent,
                postureScore = firstFloat(
                    video?.float("postureScore"),
                    video?.float("posture_score"),
                    metrics?.float("postureScore"),
                    metrics?.float("posture_score")
                ),
                shoulderAlignmentScore = firstFloat(
                    video?.float("shoulderAlignmentScore"),
                    video?.float("shoulder_alignment_score"),
                    metrics?.float("shoulderAlignmentScore"),
                    metrics?.float("shoulder_alignment_score")
                ),
                headPosition = firstNonBlank(
                    video?.str("headPosition"),
                    video?.str("head_position"),
                    metrics?.str("headPosition"),
                    metrics?.str("head_position")
                ),
                framingScore = firstFloat(
                    video?.float("framingScore"),
                    video?.float("framing_score"),
                    metrics?.float("framingScore"),
                    metrics?.float("framing_score")
                ),
                gestureActivity = firstFloat(
                    video?.float("gestureActivity"),
                    video?.float("gesture_activity"),
                    metrics?.float("gestureActivity"),
                    metrics?.float("gesture_activity")
                ),
                lightingWarning = firstNonBlank(
                    video?.str("lightingWarning"),
                    video?.str("lighting_warning"),
                    metrics?.str("lightingWarning"),
                    metrics?.str("lighting_warning")
                ),
                occlusionWarning = firstBool(
                    video?.bool("occlusionWarning"),
                    video?.bool("occlusion_warning"),
                    metrics?.bool("occlusionWarning"),
                    metrics?.bool("occlusion_warning")
                ),
                landmarkConfidence = firstFloat(
                    video?.float("landmarkConfidence"),
                    video?.float("landmark_confidence"),
                    metrics?.float("landmarkConfidence"),
                    metrics?.float("landmark_confidence")
                ),
                sentimentLabel = rawSentiment,
                // Sentiment is always derived from transcript text, never vocal tone.
                sentimentSource = if (rawSentiment != null) TEXT_SENTIMENT_SOURCE else null,
                sentenceCount = firstInt(
                    language?.int("sentenceCount"),
                    language?.int("sentence_count"),
                    metrics?.int("sentenceCount"),
                    metrics?.int("sentence_count")
                ),
                avgSentenceLengthWords = firstFloat(
                    language?.float("avgSentenceLengthWords"),
                    language?.float("avg_sentence_length_words"),
                    metrics?.float("avgSentenceLengthWords"),
                    metrics?.float("avg_sentence_length_words")
                ),
                lexicalDiversityTtr = firstFloat(
                    language?.float("lexicalDiversityTtr"),
                    language?.float("lexical_diversity_ttr"),
                    metrics?.float("lexicalDiversityTtr"),
                    metrics?.float("lexical_diversity_ttr")
                ),
                responseRelevance = firstFloat(
                    language?.float("responseRelevance"),
                    language?.float("response_relevance"),
                    metrics?.float("responseRelevance"),
                    metrics?.float("response_relevance")
                ),
                experimentalCoherenceScore = firstFloat(
                    root.float("experimentalCoherenceScore"),
                    root.float("experimental_coherence_score"),
                    language?.float("experimentalCoherenceScore"),
                    language?.float("experimental_coherence_score"),
                    sentimentObj?.float("experimental_coherence_score"),
                    metrics?.float("experimentalCoherenceScore"),
                    metrics?.float("experimental_coherence_score")
                ),
                multimodalConsistency = firstFloat(
                    fusion?.float("multimodalConsistency"),
                    fusion?.float("multimodal_consistency"),
                    metrics?.float("multimodalConsistency"),
                    metrics?.float("multimodal_consistency")
                ),
                modalityCoveragePercent = firstFloat(
                    fusion?.float("modalityCoveragePercent"),
                    fusion?.float("modality_coverage_percent"),
                    metrics?.float("modalityCoveragePercent"),
                    metrics?.float("modality_coverage_percent")
                ),
                observationNote = observationNote,
                playbackUrl = firstNonBlank(
                    root.str("playbackUrl"),
                    root.str("playback_url")
                ),
                analysisNotes = notes.toList(),
                audioSignalQuality = firstNonBlank(
                    root.str("audioSignalQuality"),
                    root.str("audio_signal_quality"),
                    audio?.str("signalQuality"),
                    audio?.str("signal_quality")
                ),
                peakDbfs = firstFloat(
                    audioDiag?.float("peakDbfs"),
                    audioDiag?.float("peak_dbfs"),
                    audio?.float("peakDbfs"),
                    audio?.float("peak_dbfs")
                ),
                noiseFloorDbfs = firstFloat(
                    audioDiag?.float("noiseFloorDbfs"),
                    audioDiag?.float("noise_floor_dbfs"),
                    audio?.float("noiseFloorDbfs"),
                    audio?.float("noise_floor_dbfs")
                ),
                snrDb = firstFloat(
                    audioDiag?.float("snrDb"),
                    audioDiag?.float("snr_db"),
                    audio?.float("snrDb"),
                    audio?.float("snr_db")
                ),
                clippingRatio = firstFloat(
                    audioDiag?.float("clippingRatio"),
                    audioDiag?.float("clipping_ratio"),
                    audio?.float("clippingRatio"),
                    audio?.float("clipping_ratio")
                ),
                evidenceCoverage = evidenceObj?.let { ev ->
                    EvidenceCoverageUi(
                        level = firstNonBlank(ev.str("level"), ev.str("tier")),
                        availablePillars = firstInt(
                            ev.int("measuredPillarCount"),
                            ev.int("availablePillars"),
                            ev.int("available_pillars")
                        ),
                        totalPillars = firstInt(
                            ev.int("totalPillarCount"),
                            ev.int("totalPillars"),
                            ev.int("total_pillars")
                        ),
                        availableWeight = firstFloat(
                            ev.float("measuredWeightRatio"),
                            ev.float("availableWeight"),
                            ev.float("available_weight")
                        ),
                        totalWeight = firstFloat(ev.float("totalWeight"), ev.float("total_weight")),
                        ratioPercent = firstFloat(
                            ev.float("coveragePercent"),
                            ev.float("coverage_percent"),
                            ev.float("ratioPercent"),
                            ev.float("ratio_percent")
                        ),
                        summary = firstNonBlank(ev.str("note"), ev.str("summary"), ev.str("reason"))
                    )
                },
                pillarContributions = parsePillarContributions(
                    root.get("pillarContributions") ?: root.get("pillar_contributions")
                ),
                mediaInfo = mediaObj?.let { m ->
                    MediaInfoUi(
                        container = firstNonBlank(m.str("container"), m.str("format")),
                        videoCodec = firstNonBlank(m.str("videoCodec"), m.str("video_codec")),
                        audioCodec = firstNonBlank(m.str("audioCodec"), m.str("audio_codec")),
                        width = m.int("width"),
                        height = m.int("height"),
                        frameRate = firstFloat(m.float("frameRate"), m.float("frame_rate"), m.float("fps")),
                        audioSampleRateHz = firstInt(m.int("audioSampleRateHz"), m.int("audio_sample_rate_hz"), m.int("sampleRate")),
                        audioChannelCount = firstInt(m.int("audioChannelCount"), m.int("audio_channel_count"), m.int("channels")),
                        bitrateBps = firstInt(m.int("bitrateBps"), m.int("bitrate_bps"))?.toLong()
                    )
                },
                extractionDiagnostics = buildStringMap(extractionObj)
            )
        }

        private fun parsePillarContributions(element: JsonElement?): List<PillarContributionUi> {
            if (element == null || element.isJsonNull) return emptyList()
            val out = mutableListOf<PillarContributionUi>()
            val items: List<JsonObject> = when {
                element.isJsonArray -> element.asJsonArray.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                element.isJsonObject -> element.asJsonObject.entrySet().mapNotNull { it.value.takeIf { e -> e.isJsonObject }?.asJsonObject }
                else -> emptyList()
            }
            for (obj in items) {
                val pillar = firstNonBlank(obj.str("key"), obj.str("pillar"), obj.str("name")) ?: continue
                val label = firstNonBlank(obj.str("label"), obj.str("displayName")) ?: pillar
                val status = obj.str("status")
                out.add(
                    PillarContributionUi(
                        pillar = pillar,
                        label = label,
                        weight = firstFloat(obj.float("weight"), obj.float("baseWeight")),
                        normalizedWeight = firstFloat(
                            obj.float("effectiveWeight"),
                            obj.float("normalizedWeight"),
                            obj.float("normalized_weight")
                        ),
                        score = firstFloat(obj.float("score")),
                        included = obj.bool("included")
                            ?: (status.equals("measured", ignoreCase = true) || (status == null && obj.float("score") != null)),
                        reason = firstNonBlank(obj.str("reason"), obj.str("unavailableReason"))
                    )
                )
            }
            return out
        }

        private fun parseWordTimestamps(arr: JsonArray?): List<WordTimestampUi> {
            if (arr == null) return emptyList()
            val out = ArrayList<WordTimestampUi>(arr.size())
            for (el in arr) {
                if (!el.isJsonObject) continue
                val obj = el.asJsonObject
                val word = firstNonBlank(obj.str("word"), obj.str("text")) ?: continue
                val startSec = firstFloat(obj.float("start"), obj.float("startSec"), obj.float("start_sec")) ?: continue
                val endSec = firstFloat(obj.float("end"), obj.float("endSec"), obj.float("end_sec"))
                val confidence = firstFloat(obj.float("confidence"), obj.float("probability"))
                out.add(
                    WordTimestampUi(
                        word = word,
                        startSec = startSec.coerceAtLeast(0f),
                        endSec = endSec?.coerceAtLeast(0f),
                        confidence = confidence
                    )
                )
            }
            return out
        }

        private fun parseTimeline(arr: JsonArray?): List<TimelineBucketUi> {
            if (arr == null) return emptyList()
            val out = ArrayList<TimelineBucketUi>(arr.size())
            arr.forEachIndexed { index, el ->
                if (!el.isJsonObject) return@forEachIndexed
                val obj = el.asJsonObject
                val startSec = firstFloat(
                    obj.float("startSec"),
                    obj.float("start_sec"),
                    obj.float("start"),
                    obj.float("time_sec"),
                    obj.float("second")
                )
                val label = firstNonBlank(
                    obj.str("timeLabel"),
                    obj.str("time_label"),
                    obj.str("label"),
                    obj.str("time")
                ) ?: startSec?.let { formatSecondsLabel(it) } ?: "${index * 5}s"
                val wpm = firstFloat(obj.float("wpm"), obj.float("wordsPerMinute"), obj.float("words_per_minute"))
                    ?.takeIf { it > 0f }
                val avgRms = firstFloat(
                    obj.float("avgRms"),
                    obj.float("avg_rms"),
                    obj.float("rmsDbfs"),
                    obj.float("rms_dbfs"),
                    obj.float("rms")
                )
                val postureLabel = firstNonBlank(
                    obj.str("postureLabel"),
                    obj.str("posture_label"),
                    obj.str("posture")
                )
                out.add(
                    TimelineBucketUi(
                        timeLabel = label,
                        startSec = startSec,
                        wpm = wpm,
                        avgRms = avgRms,
                        postureLabel = postureLabel
                    )
                )
            }
            return out
        }

        private fun formatSecondsLabel(seconds: Float): String {
            val total = seconds.roundToInt().coerceAtLeast(0)
            val m = total / 60
            val s = total % 60
            return if (m > 0) "${m}:${s.toString().padStart(2, '0')}" else "${s}s"
        }

        private fun buildStringMap(obj: JsonObject?): Map<String, String> {
            if (obj == null) return emptyMap()
            val map = linkedMapOf<String, String>()
            for ((key, value) in obj.entrySet()) {
                val str = value.asSafeString()
                if (str != null) {
                    map[key] = str
                }
            }
            return map
        }

        private fun JsonObject.obj(key: String): JsonObject? =
            get(key)?.takeIf { it.isJsonObject }?.asJsonObject

        private fun JsonObject.arr(key: String): JsonArray? =
            get(key)?.takeIf { it.isJsonArray }?.asJsonArray

        private fun JsonObject.str(key: String): String? =
            get(key)?.asSafeString()

        private fun JsonObject.float(key: String): Float? {
            val el = get(key) ?: return null
            if (!el.isJsonPrimitive) return null
            val prim = el.asJsonPrimitive
            val value = when {
                prim.isNumber -> runCatching { prim.asDouble }.getOrNull()
                prim.isString -> prim.asString.trim().toDoubleOrNull()
                else -> null
            } ?: return null
            return if (value.isFinite()) value.toFloat() else null
        }

        private fun JsonObject.int(key: String): Int? {
            val el = get(key) ?: return null
            if (!el.isJsonPrimitive) return null
            val prim = el.asJsonPrimitive
            val value = when {
                prim.isNumber -> runCatching { prim.asDouble }.getOrNull()
                prim.isString -> prim.asString.trim().toDoubleOrNull()
                else -> null
            } ?: return null
            return if (value.isFinite()) value.roundToInt() else null
        }

        private fun JsonObject.bool(key: String): Boolean? {
            val el = get(key) ?: return null
            if (!el.isJsonPrimitive) return null
            val prim = el.asJsonPrimitive
            return when {
                prim.isBoolean -> prim.asBoolean
                prim.isString -> when (prim.asString.trim().lowercase()) {
                    "true" -> true
                    "false" -> false
                    else -> null
                }
                else -> null
            }
        }

        private fun JsonElement.asSafeString(): String? {
            if (!isJsonPrimitive) return null
            val prim = asJsonPrimitive
            if (!prim.isString) return null
            return prim.asString.trim().takeIf { it.isNotEmpty() }
        }

        private fun firstNonBlank(vararg values: String?): String? =
            values.firstOrNull { !it.isNullOrBlank() }?.trim()

        private fun firstFloat(vararg values: Float?): Float? =
            values.firstOrNull { it != null && it.isFinite() }

        private fun firstInt(vararg values: Int?): Int? =
            values.firstOrNull { it != null }

        private fun firstBool(vararg values: Boolean?): Boolean? =
            values.firstOrNull { it != null }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalysisViewModel private constructor(
    private val recordingRepository: RecordingRepository,
    private val recordingSyncRepository: RecordingSyncRepository,
    private val authSessionProvider: AuthSessionProvider,
    private val mediaExportManager: MediaExportManager?,
    @Suppress("UNUSED_PARAMETER") marker: Boolean
) : ViewModel() {

    @Inject
    constructor(
        recordingRepository: RecordingRepository,
        recordingSyncRepository: RecordingSyncRepository,
        authSessionProvider: AuthSessionProvider,
        mediaExportManager: MediaExportManager
    ) : this(
        recordingRepository = recordingRepository,
        recordingSyncRepository = recordingSyncRepository,
        authSessionProvider = authSessionProvider,
        mediaExportManager = mediaExportManager,
        marker = true
    )

    constructor(
        recordingRepository: RecordingRepository,
        recordingSyncRepository: RecordingSyncRepository,
        authSessionProvider: AuthSessionProvider
    ) : this(
        recordingRepository = recordingRepository,
        recordingSyncRepository = recordingSyncRepository,
        authSessionProvider = authSessionProvider,
        mediaExportManager = null,
        marker = true
    )

    private val _recording = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _recording

    private val _parsedAnalysis = MutableStateFlow(ParsedReflectionAnalysis())
    val parsedAnalysis: StateFlow<ParsedReflectionAnalysis> = _parsedAnalysis

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _notFound = MutableStateFlow(false)
    val notFound: StateFlow<Boolean> = _notFound

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    private val _previousComparable = MutableStateFlow<PreviousReflectionComparison?>(null)
    val previousComparable: StateFlow<PreviousReflectionComparison?> = _previousComparable

    private val _sessionState = MutableStateFlow(AuthSessionState())
    val sessionState: StateFlow<AuthSessionState> = _sessionState

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage

    private val selectedRecordingId = MutableStateFlow<String?>(null)

    private val activeScopeFlow = authSessionProvider.sessionState
        .map { state -> state.userId?.takeIf { it.isNotBlank() } ?: Recording.LOCAL_SCOPE }
        .distinctUntilChanged()

    init {
        viewModelScope.launch {
            authSessionProvider.sessionState.collect { state ->
                _sessionState.value = state
            }
        }
        viewModelScope.launch {
            combine(
                selectedRecordingId.filterNotNull().distinctUntilChanged(),
                activeScopeFlow
            ) { recordingId, activeScope ->
                recordingId to activeScope
            }
                .flatMapLatest { (recordingId, activeScope) ->
                    _isLoading.value = true
                    _notFound.value = false
                    recordingRepository.getById(recordingId)
                        .map { rec -> rec?.takeIf { it.userScope == activeScope } }
                }
                .collect { rec ->
                    _recording.value = rec
                    _isLoading.value = false
                    _notFound.value = rec == null
                    _parsedAnalysis.value = ParsedReflectionAnalysis.fromJson(rec?.analysisJson)
                    _isSyncing.value = rec?.syncStatus in setOf(
                        SyncStatus.UPLOADING,
                        SyncStatus.UPLOADED,
                        SyncStatus.PROCESSING
                    )
                }
        }
        viewModelScope.launch {
            _recording
                .map { rec -> rec?.takeIf { it.syncStatus == SyncStatus.COMPLETED } }
                .distinctUntilChanged { old, new ->
                    old?.id == new?.id &&
                        old?.userScope == new?.userScope &&
                        old?.overallScore == new?.overallScore &&
                        old?.wordsPerMinute == new?.wordsPerMinute &&
                        old?.fillerWordsCount == new?.fillerWordsCount
                }
                .flatMapLatest { current ->
                    if (current == null) {
                        flowOf(null)
                    } else {
                        recordingRepository.getAllForScope(current.userScope)
                            .map { list -> PreviousReflectionComparison.compute(current, list) }
                    }
                }
                .collect { comparison ->
                    _previousComparable.value = comparison
                }
        }
    }

    fun loadRecording(recordingId: String) {
        if (recordingId.isBlank()) {
            _isLoading.value = false
            _notFound.value = true
            return
        }
        selectedRecordingId.value = recordingId
    }

    private fun activeUserScope(): String =
        _sessionState.value.userId?.takeIf { it.isNotBlank() } ?: Recording.LOCAL_SCOPE

    private fun isOwnedByActiveScope(recording: Recording?): Boolean =
        recording != null && recording.userScope == activeUserScope()

    fun retrySync(recordingId: String) {
        viewModelScope.launch {
            val current = _recording.value?.takeIf { it.id == recordingId }
                ?: recordingRepository.getByIdOnce(recordingId)
            if (!isOwnedByActiveScope(current)) return@launch
            recordingSyncRepository.enqueueUploadNow(recordingId)
            if (current?.syncStatus == SyncStatus.UPLOADED || current?.syncStatus == SyncStatus.PROCESSING) {
                runCatching { recordingSyncRepository.refreshStatusOnce(recordingId) }
            }
        }
    }

    fun refreshStatus(recordingId: String) {
        viewModelScope.launch {
            val current = _recording.value?.takeIf { it.id == recordingId }
                ?: recordingRepository.getByIdOnce(recordingId)
            if (!isOwnedByActiveScope(current)) return@launch
            runCatching { recordingSyncRepository.refreshStatusOnce(recordingId) }
        }
    }

    fun retryExport(recordingId: String) {
        val manager = mediaExportManager ?: return
        if (_isExporting.value) return
        viewModelScope.launch {
            val current = _recording.value?.takeIf { it.id == recordingId }
                ?: recordingRepository.getByIdOnce(recordingId)
            if (!isOwnedByActiveScope(current)) return@launch
            _isExporting.value = true
            _exportMessage.value = null
            try {
                when (val result = manager.exportVideoRecording(recordingId)) {
                    is ExportResult.Success -> {
                        _exportMessage.value = "Saved to Movies/future-you/${result.fileName}"
                    }
                    is ExportResult.AlreadyExported -> {
                        _exportMessage.value = "Already saved to Movies/future-you/${result.fileName}"
                    }
                    is ExportResult.Failure -> {
                        _exportMessage.value = result.message
                    }
                    is ExportResult.NotApplicable -> {
                        _exportMessage.value = result.reason
                    }
                }
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun clearExportMessage() {
        _exportMessage.value = null
    }

    fun deleteRecording(recordingId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val current = _recording.value?.takeIf { it.id == recordingId }
                ?: recordingRepository.getByIdOnce(recordingId)
            if (!isOwnedByActiveScope(current)) return@launch
            recordingRepository.deleteWithMedia(recordingId) { id ->
                recordingSyncRepository.cancelSync(id)
            }
            onDeleted()
        }
    }
}
