package com.yash.futureyou.data.sharedcontent

import android.content.Context
import android.content.res.AssetManager
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.yash.futureyou.data.learn.FlashLesson
import com.yash.futureyou.data.learn.LessonCard
import com.yash.futureyou.data.learn.LessonLevel
import com.yash.futureyou.data.play.CameraMode
import com.yash.futureyou.data.play.ChoiceItem
import com.yash.futureyou.data.play.GameKind
import com.yash.futureyou.data.play.GamificationBadge
import com.yash.futureyou.data.play.OrderItem
import com.yash.futureyou.data.play.PlayGame
import com.yash.futureyou.data.play.PlayGuide
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayTask
import com.yash.futureyou.data.play.PlayTaskType
import com.yash.futureyou.data.play.PlayerRank
import com.yash.futureyou.data.play.QuizItem

const val ANDROID_SUPPORTED_SCHEMA_VERSION = 1
val ANDROID_SUPPORTED_MAJOR_VERSIONS: Set<Int> = setOf(1)

enum class CompatibilityIssueCode {
    UNSUPPORTED_CONTENT_VERSION,
    UNSUPPORTED_SCHEMA_VERSION,
    INVALID_CONTENT_FORMAT,
    UNSUPPORTED_CARD_KIND,
    UNSUPPORTED_GAME_KIND,
    UNSUPPORTED_TASK_TYPE
}

enum class ContentBundleStatus {
    LOADED,
    REJECTED_INCOMPATIBLE,
    REJECTED_INVALID,
    RETAINED_FALLBACK
}

data class ContentCompatibilityIssue(
    val domain: String,
    val itemId: String,
    val code: CompatibilityIssueCode,
    val rawValue: String,
    val fallbackApplied: String
)

data class SharedContentVersionManifest(
    val schemaVersion: Int,
    val contentVersion: String,
    val supportedMajorVersions: List<Int> = listOf(1),
    val minWebContentVersion: String = "1.0.0",
    val minAndroidContentVersion: String = "1.0.0",
    val learnLessonCount: Int = 18,
    val playLevelCount: Int = 18,
    val badgeCount: Int = 35,
    val rankCount: Int = 10,
    val updatedAt: String = ""
)

data class VersionCompatibilityResult(
    val compatible: Boolean,
    val majorVersion: Int?,
    val issueCode: CompatibilityIssueCode? = null,
    val reason: String? = null
)

data class SharedScoringMetadataDto(
    val schemaVersion: Int = 1,
    val contentVersion: String = "1.0.0"
)

data class VoiceScoringConfig(
    val rmsThreshold: Double = 0.02,
    val fillerWords: List<String> = listOf(
        "um", "uh", "like", "basically", "so", "you", "know", "actually", "literally", "right"
    )
)

data class StarThresholdsConfig(
    val oneStarDelta: Int = 0,
    val twoStarDelta: Int = 8,
    val threeStarDelta: Int = 15
)

data class BreakdownScoringConfig(
    val minTargetSeconds: Int = 8,
    val maxTargetSeconds: Int = 120,
    val warmupWeight: Double = 50.0,
    val speakingWeight: Double = 30.0,
    val challengesWeight: Double = 20.0,
    val lowSpeakingPromptRatio: Double = 0.6,
    val defaultPostureCheckpointCount: Int = 4
)

data class QuizScoringConfig(
    val timerSeconds: Int = 8,
    val lives: Int = 3,
    val baseWeight: Double = 0.88,
    val maxStreakBonus: Double = 10.0,
    val streakBonusPerHit: Double = 2.0,
    val maxPointsBonus: Double = 6.0,
    val pointsPerBonusStep: Int = 40
)

data class XpScoringConfig(
    val replayStarImprovementMultiplier: Double = 0.2,
    val replayScoreImprovementMultiplier: Double = 0.1,
    val dailyReflectionBaseXp: Int = 50,
    val dailyReflectionScoreBonusThreshold: Int = 80,
    val dailyReflectionScoreBonusMultiplier: Double = 1.5,
    val zeroFillersScoreThreshold: Int = 95
)

data class PlayScoringConfig(
    val schemaVersion: Int = 1,
    val contentVersion: String = "1.0.0",
    val voice: VoiceScoringConfig = VoiceScoringConfig(),
    val stars: StarThresholdsConfig = StarThresholdsConfig(),
    val breakdown: BreakdownScoringConfig = BreakdownScoringConfig(),
    val quiz: QuizScoringConfig = QuizScoringConfig(),
    val xp: XpScoringConfig = XpScoringConfig()
)

data class StreakMultiplierRule(
    val minDays: Int = 0,
    val multiplier: Double = 1.0,
    val label: String = "No streak bonus yet"
)

data class MilestoneBadgesConfig(
    val zeroFillersBadgeId: String = "badge-zero-fillers",
    val zeroFillersMinScore: Int = 95,
    val questCompleteBadgeId: String = "badge-quest-complete"
)

val DEFAULT_PLAY_SCORING_CONFIG = PlayScoringConfig()
val DEFAULT_STREAK_MULTIPLIERS: List<StreakMultiplierRule> = listOf(
    StreakMultiplierRule(minDays = 7, multiplier = 1.2, label = "+20% XP bonus"),
    StreakMultiplierRule(minDays = 3, multiplier = 1.1, label = "+10% XP bonus"),
    StreakMultiplierRule(minDays = 0, multiplier = 1.0, label = "No streak bonus yet")
)
val DEFAULT_MILESTONE_BADGES = MilestoneBadgesConfig()

data class SharedContentBundle(
    val status: ContentBundleStatus = ContentBundleStatus.LOADED,
    val rejected: Boolean = false,
    val rejectionReason: String? = null,
    val version: SharedContentVersionManifest,
    val flashLessons: List<FlashLesson>,
    val orderedLearnLessons: List<FlashLesson>,
    val legacyAliases: Map<String, String>,
    val playLevels: List<PlayLevel>,
    val playerRanks: List<PlayerRank>,
    val streakMultipliers: List<StreakMultiplierRule> = DEFAULT_STREAK_MULTIPLIERS,
    val milestoneBadges: MilestoneBadgesConfig = DEFAULT_MILESTONE_BADGES,
    val taskBadgeIds: Map<PlayTaskType, String>,
    val allBadges: List<GamificationBadge>,
    val scoringConfig: PlayScoringConfig = DEFAULT_PLAY_SCORING_CONFIG,
    val scoringMetadata: SharedScoringMetadataDto? = null,
    val compatibilityIssues: List<ContentCompatibilityIssue> = emptyList()
)

private data class LearnCatalogDto(
    val schemaVersion: Int? = null,
    val contentVersion: String? = null,
    val lessons: List<LessonDto>? = null,
    val legacyRouteAliases: List<LegacyAliasDto>? = null
)

private data class LegacyAliasDto(
    val legacyId: String,
    val canonicalId: String
)

private data class LessonDto(
    val id: String? = null,
    val title: String? = null,
    val legacyLearnId: String? = null,
    val level: String = "easy",
    val minutes: Int = 3,
    val playLevelId: String? = null,
    val playLevelNumber: Int = 0,
    val flashOrder: Int = 0,
    val cards: List<JsonObject>? = null
)

private data class PlayCatalogDto(
    val schemaVersion: Int? = null,
    val contentVersion: String? = null,
    val gameHowTo: Map<String, String>? = null,
    val levels: List<PlayLevelDto>? = null,
    val badges: List<GamificationBadge>? = null,
    val taskBadgeIds: Map<String, String>? = null
)

private data class PlayTaskDto(
    val type: String? = null,
    val durationSec: Int = 45,
    val title: String? = null,
    val instruction: String? = null
)

private data class PlayGameDto(
    val kind: String? = null,
    val label: String? = null,
    val summary: String? = null,
    val camera: String = "none",
    val needsMic: Boolean = false,
    val speakSeconds: Int = 0,
    val phrases: List<String>? = null,
    val quiz: List<QuizItem>? = null,
    val order: List<OrderItem>? = null,
    val choices: List<ChoiceItem>? = null,
    val prompt: String? = null,
    val fillers: String? = null,
    val emotions: List<String>? = null,
    val topics: List<String>? = null,
    val challenges: List<String>? = null,
    val howToPlay: String? = null
)

private data class PlayLevelDto(
    val id: String? = null,
    val level: Int = 0,
    val title: String? = null,
    val tagline: String? = null,
    val category: String? = null,
    val difficulty: Int = 0,
    val prompt: String? = null,
    val task: PlayTaskDto? = null,
    val game: PlayGameDto? = null,
    val guide: PlayGuide? = null,
    val durationTargetSec: Int = 45,
    val focusMetrics: List<String>? = null,
    val unlockAfterScore: Int = 60,
    val xpReward: Int = 40,
    val badge: String? = null
)

private data class ProgressionConfigDto(
    val schemaVersion: Int? = null,
    val contentVersion: String? = null,
    val playerRanks: List<PlayerRank>? = null,
    val streakMultipliers: List<StreakMultiplierRule>? = null,
    val milestoneBadges: MilestoneBadgesConfig? = null
)

object SharedContentCatalog {
    private val gson = Gson()
    private const val ASSETS_PREFIX = "shared-content"

    @Volatile
    private var appAssets: AssetManager? = null

    @Volatile
    private var cachedBundle: SharedContentBundle? = null

    fun initialize(context: Context) {
        val assets = context.applicationContext.assets
        appAssets = assets
        synchronized(this) {
            val previousCompatible = cachedBundle?.takeUnless { it.rejected }
            cachedBundle = loadFromAssets(assets, previousCompatible)
        }
    }

    val bundle: SharedContentBundle
        get() {
            cachedBundle?.let { return it }
            return synchronized(this) {
                cachedBundle ?: run {
                    val loaded = appAssets?.let { loadFromAssets(it, null) } ?: loadFromClasspath(previousCompatible = null)
                    cachedBundle = loaded
                    loaded
                }
            }
        }

    fun checkVersionCompatibility(
        schemaVersion: Int?,
        contentVersion: String?
    ): VersionCompatibilityResult {
        if (schemaVersion == null || schemaVersion < 1 || schemaVersion > ANDROID_SUPPORTED_SCHEMA_VERSION) {
            return VersionCompatibilityResult(
                compatible = false,
                majorVersion = null,
                issueCode = CompatibilityIssueCode.UNSUPPORTED_SCHEMA_VERSION,
                reason = "Unsupported schemaVersion $schemaVersion (Android supports 1..$ANDROID_SUPPORTED_SCHEMA_VERSION)."
            )
        }
        val rawVersion = contentVersion?.trim().orEmpty()
        val parts = rawVersion.split(".")
        val major = if (parts.size == 3 && parts.all { p -> p.isNotEmpty() && p.all { it.isDigit() } }) {
            parts[0].toIntOrNull()
        } else {
            null
        }
        if (major == null || major < 1) {
            return VersionCompatibilityResult(
                compatible = false,
                majorVersion = null,
                issueCode = CompatibilityIssueCode.INVALID_CONTENT_FORMAT,
                reason = "Invalid semantic contentVersion \"$contentVersion\"."
            )
        }
        if (!ANDROID_SUPPORTED_MAJOR_VERSIONS.contains(major)) {
            return VersionCompatibilityResult(
                compatible = false,
                majorVersion = major,
                issueCode = CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                reason = "Unsupported content major version $major (Android supports $ANDROID_SUPPORTED_MAJOR_VERSIONS)."
            )
        }
        return VersionCompatibilityResult(compatible = true, majorVersion = major)
    }

    fun loadFromAssets(
        assetManager: AssetManager,
        previousCompatible: SharedContentBundle? = null
    ): SharedContentBundle {
        return try {
            fun readAsset(rel: String): String =
                assetManager.open("$ASSETS_PREFIX/$rel").bufferedReader(Charsets.UTF_8).use { it.readText() }

            parseFromJson(
                versionJson = readAsset("version.json"),
                learnJson = readAsset("learn/lessons.json"),
                playJson = readAsset("play/levels.json"),
                progressionJson = readAsset("scoring/progression.json"),
                scoringJson = readAsset("scoring/play-scoring.json"),
                previousCompatible = previousCompatible
            )
        } catch (t: Throwable) {
            rejectBundle(
                status = ContentBundleStatus.REJECTED_INVALID,
                reason = "Failed to read Android shared-content assets: ${t.message ?: t::class.simpleName}",
                issues = listOf(
                    ContentCompatibilityIssue(
                        domain = "version",
                        itemId = "assets/shared-content",
                        code = CompatibilityIssueCode.INVALID_CONTENT_FORMAT,
                        rawValue = t::class.simpleName ?: "IOError",
                        fallbackApplied = if (previousCompatible != null) "retained_fallback" else "rejected_empty"
                    )
                ),
                previousCompatible = previousCompatible
            )
        }
    }

    fun loadFromClasspath(
        classLoader: ClassLoader = SharedContentCatalog::class.java.classLoader!!,
        previousCompatible: SharedContentBundle? = null
    ): SharedContentBundle {
        return try {
            fun readResource(rel: String): String {
                val stream = classLoader.getResourceAsStream("$ASSETS_PREFIX/$rel")
                    ?: throw IllegalStateException("Missing classpath resource: $ASSETS_PREFIX/$rel")
                return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }

            parseFromJson(
                versionJson = readResource("version.json"),
                learnJson = readResource("learn/lessons.json"),
                playJson = readResource("play/levels.json"),
                progressionJson = readResource("scoring/progression.json"),
                scoringJson = readResource("scoring/play-scoring.json"),
                previousCompatible = previousCompatible
            )
        } catch (t: Throwable) {
            rejectBundle(
                status = ContentBundleStatus.REJECTED_INVALID,
                reason = "Failed to load shared-content resources: ${t.message ?: t::class.simpleName}",
                issues = listOf(
                    ContentCompatibilityIssue(
                        domain = "version",
                        itemId = "classpath/shared-content",
                        code = CompatibilityIssueCode.INVALID_CONTENT_FORMAT,
                        rawValue = t::class.simpleName ?: "ResourceError",
                        fallbackApplied = if (previousCompatible != null) "retained_fallback" else "rejected_empty"
                    )
                ),
                previousCompatible = previousCompatible
            )
        }
    }

    fun parseFromJson(
        versionJson: String,
        learnJson: String,
        playJson: String,
        progressionJson: String,
        scoringJson: String? = null,
        previousCompatible: SharedContentBundle? = null
    ): SharedContentBundle {
        val issues = mutableListOf<ContentCompatibilityIssue>()

        fun rejectWithCode(
            domain: String,
            itemId: String,
            code: CompatibilityIssueCode,
            rawValue: String,
            reason: String
        ): SharedContentBundle {
            issues.add(
                ContentCompatibilityIssue(
                    domain = domain,
                    itemId = itemId,
                    code = code,
                    rawValue = rawValue,
                    fallbackApplied = if (previousCompatible != null) "retained_fallback" else "rejected_empty"
                )
            )
            val status = if (code == CompatibilityIssueCode.INVALID_CONTENT_FORMAT) {
                ContentBundleStatus.REJECTED_INVALID
            } else {
                ContentBundleStatus.REJECTED_INCOMPATIBLE
            }
            return rejectBundle(status, reason, issues, previousCompatible)
        }

        val version = runCatching { gson.fromJson(versionJson, SharedContentVersionManifest::class.java) }.getOrNull()
            ?: return rejectWithCode("version", "version.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "unparseable", "Malformed version.json.")

        val manifestCheck = checkVersionCompatibility(version.schemaVersion, version.contentVersion)
        if (!manifestCheck.compatible) {
            return rejectWithCode(
                "version",
                "version.json",
                manifestCheck.issueCode ?: CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                "${version.schemaVersion}:${version.contentVersion}",
                manifestCheck.reason ?: "Incompatible version.json."
            )
        }

        val learnDto = runCatching { gson.fromJson(learnJson, LearnCatalogDto::class.java) }.getOrNull()
            ?: return rejectWithCode("learn", "learn/lessons.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "unparseable", "Malformed learn/lessons.json.")
        val learnVersionCheck = checkVersionCompatibility(learnDto.schemaVersion, learnDto.contentVersion)
        if (!learnVersionCheck.compatible) {
            return rejectWithCode(
                "version",
                "learn/lessons.json",
                learnVersionCheck.issueCode ?: CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                "${learnDto.schemaVersion}:${learnDto.contentVersion}",
                learnVersionCheck.reason ?: "Incompatible learn/lessons.json."
            )
        }
        val rawLessons = learnDto.lessons
            ?: return rejectWithCode("learn", "learn/lessons.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "lessons=null", "Malformed learn/lessons.json: missing lessons array.")

        val playDto = runCatching { gson.fromJson(playJson, PlayCatalogDto::class.java) }.getOrNull()
            ?: return rejectWithCode("play", "play/levels.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "unparseable", "Malformed play/levels.json.")
        val playVersionCheck = checkVersionCompatibility(playDto.schemaVersion, playDto.contentVersion)
        if (!playVersionCheck.compatible) {
            return rejectWithCode(
                "version",
                "play/levels.json",
                playVersionCheck.issueCode ?: CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                "${playDto.schemaVersion}:${playDto.contentVersion}",
                playVersionCheck.reason ?: "Incompatible play/levels.json."
            )
        }
        val rawLevels = playDto.levels
            ?: return rejectWithCode("play", "play/levels.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "levels=null", "Malformed play/levels.json: missing levels array.")
        val rawBadges = playDto.badges
            ?: return rejectWithCode("play", "play/levels.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "badges=null", "Malformed play/levels.json: missing badges array.")

        val progressionDto = runCatching { gson.fromJson(progressionJson, ProgressionConfigDto::class.java) }.getOrNull()
            ?: return rejectWithCode("scoring", "scoring/progression.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "unparseable", "Malformed scoring/progression.json.")
        val progVersionCheck = checkVersionCompatibility(progressionDto.schemaVersion, progressionDto.contentVersion)
        if (!progVersionCheck.compatible) {
            return rejectWithCode(
                "version",
                "scoring/progression.json",
                progVersionCheck.issueCode ?: CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                "${progressionDto.schemaVersion}:${progressionDto.contentVersion}",
                progVersionCheck.reason ?: "Incompatible scoring/progression.json."
            )
        }
        val rawRanks = progressionDto.playerRanks
            ?: return rejectWithCode("scoring", "scoring/progression.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "playerRanks=null", "Malformed scoring/progression.json: missing playerRanks.")

        val resolvedStreakMultipliers = progressionDto.streakMultipliers
            ?.filter { it.multiplier.isFinite() && it.multiplier > 0.0 }
            ?.sortedByDescending { it.minDays }
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_STREAK_MULTIPLIERS

        val resolvedMilestoneBadges = progressionDto.milestoneBadges
            ?.let { raw ->
                MilestoneBadgesConfig(
                    zeroFillersBadgeId = raw.zeroFillersBadgeId.ifBlank { DEFAULT_MILESTONE_BADGES.zeroFillersBadgeId },
                    zeroFillersMinScore = raw.zeroFillersMinScore.coerceIn(0, 100),
                    questCompleteBadgeId = raw.questCompleteBadgeId.ifBlank { DEFAULT_MILESTONE_BADGES.questCompleteBadgeId }
                )
            }
            ?: DEFAULT_MILESTONE_BADGES

        val parsedScoringConfig: PlayScoringConfig
        val scoringMeta: SharedScoringMetadataDto?
        if (scoringJson != null) {
            val rawScoring = runCatching { gson.fromJson(scoringJson, PlayScoringConfig::class.java) }.getOrNull()
                ?: return rejectWithCode("scoring", "scoring/play-scoring.json", CompatibilityIssueCode.INVALID_CONTENT_FORMAT, "unparseable", "Malformed scoring/play-scoring.json.")
            val scoringVersionCheck = checkVersionCompatibility(rawScoring.schemaVersion, rawScoring.contentVersion)
            if (!scoringVersionCheck.compatible) {
                return rejectWithCode(
                    "version",
                    "scoring/play-scoring.json",
                    scoringVersionCheck.issueCode ?: CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                    "${rawScoring.schemaVersion}:${rawScoring.contentVersion}",
                    scoringVersionCheck.reason ?: "Incompatible scoring/play-scoring.json."
                )
            }
            parsedScoringConfig = sanitizeScoringConfig(rawScoring)
            scoringMeta = SharedScoringMetadataDto(
                schemaVersion = parsedScoringConfig.schemaVersion,
                contentVersion = parsedScoringConfig.contentVersion
            )
        } else {
            parsedScoringConfig = DEFAULT_PLAY_SCORING_CONFIG
            scoringMeta = null
        }

        return try {
            val parsedLearnPairs = rawLessons.map { dto ->
                val lessonId = dto.id?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Lesson entry missing id")
                val lessonTitle = dto.title?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Lesson $lessonId missing title")
                val playLevelId = dto.playLevelId?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Lesson $lessonId missing playLevelId")
                val cardList = dto.cards ?: throw IllegalArgumentException("Lesson $lessonId missing cards")
                val cards = cardList.map { cardObj -> parseCard(lessonId, cardObj, issues) }
                val flashLesson = FlashLesson(
                    id = lessonId,
                    title = lessonTitle,
                    level = LessonLevel.fromKey(dto.level),
                    minutes = dto.minutes,
                    playLevelId = playLevelId,
                    playLevelNumber = dto.playLevelNumber,
                    cards = cards,
                    legacyLearnId = dto.legacyLearnId
                )
                dto.flashOrder to flashLesson
            }

            val flashLessons = parsedLearnPairs
                .sortedWith(compareBy({ it.first }, { it.second.playLevelNumber }))
                .map { it.second }
            val orderedLearnLessons = parsedLearnPairs
                .map { it.second }
                .sortedBy { it.playLevelNumber }

            val aliases = linkedMapOf<String, String>()
            orderedLearnLessons.forEach { lesson ->
                aliases[lesson.id] = lesson.id
                lesson.legacyLearnId?.let { aliases[it] = lesson.id }
            }
            learnDto.legacyRouteAliases.orEmpty().forEach { alias ->
                aliases[alias.legacyId] = alias.canonicalId
            }

            val gameHowToMap = playDto.gameHowTo.orEmpty()
            val playLevels = rawLevels
                .map { dto ->
                    val levelId = dto.id?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("Play level entry missing id")
                    val levelTitle = dto.title?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("Play level $levelId missing title")
                    val taskDto = dto.task ?: throw IllegalArgumentException("Play level $levelId missing task")
                    val gameDto = dto.game ?: throw IllegalArgumentException("Play level $levelId missing game")
                    val guideObj = dto.guide ?: throw IllegalArgumentException("Play level $levelId missing guide")

                    val rawTaskType = taskDto.type.orEmpty()
                    val resolvedTaskType = PlayTaskType.fromKeyOrNull(rawTaskType) ?: run {
                        issues.add(
                            ContentCompatibilityIssue(
                                domain = "play",
                                itemId = levelId,
                                code = CompatibilityIssueCode.UNSUPPORTED_TASK_TYPE,
                                rawValue = rawTaskType,
                                fallbackApplied = "clarity"
                            )
                        )
                        PlayTaskType.CLARITY
                    }

                    val rawGameKind = gameDto.kind.orEmpty()
                    val resolvedGameKind = GameKind.fromKeyOrNull(rawGameKind)
                    if (resolvedGameKind == null) {
                        issues.add(
                            ContentCompatibilityIssue(
                                domain = "play",
                                itemId = levelId,
                                code = CompatibilityIssueCode.UNSUPPORTED_GAME_KIND,
                                rawValue = rawGameKind,
                                fallbackApplied = "UNSUPPORTED->guided-practice"
                            )
                        )
                    }

                    val safeKind = resolvedGameKind ?: GameKind.UNSUPPORTED
                    // Unknown mechanics must never require unsupported mic/camera capabilities.
                    val safeCamera = if (safeKind == GameKind.UNSUPPORTED) {
                        CameraMode.NONE
                    } else {
                        CameraMode.fromKeyOrNull(gameDto.camera) ?: CameraMode.NONE
                    }
                    val safeNeedsMic = if (safeKind == GameKind.UNSUPPORTED) false else gameDto.needsMic
                    val safeSpeakSeconds = if (safeKind == GameKind.UNSUPPORTED) 0 else gameDto.speakSeconds
                    val howTo = gameDto.howToPlay ?: gameHowToMap[rawGameKind] ?: ""

                    PlayLevel(
                        id = levelId,
                        level = dto.level,
                        title = levelTitle,
                        tagline = dto.tagline.orEmpty(),
                        category = dto.category.orEmpty(),
                        difficulty = dto.difficulty,
                        prompt = dto.prompt.orEmpty(),
                        task = PlayTask(
                            type = resolvedTaskType,
                            durationSec = taskDto.durationSec,
                            title = taskDto.title.orEmpty(),
                            instruction = taskDto.instruction.orEmpty()
                        ),
                        game = PlayGame(
                            kind = safeKind,
                            label = if (safeKind == GameKind.UNSUPPORTED) "Guided practice" else gameDto.label.orEmpty(),
                            summary = gameDto.summary.orEmpty(),
                            camera = safeCamera,
                            needsMic = safeNeedsMic,
                            speakSeconds = safeSpeakSeconds,
                            phrases = gameDto.phrases.orEmpty(),
                            quiz = gameDto.quiz.orEmpty(),
                            order = gameDto.order.orEmpty(),
                            choices = gameDto.choices.orEmpty(),
                            prompt = gameDto.prompt,
                            fillers = gameDto.fillers,
                            emotions = gameDto.emotions.orEmpty(),
                            topics = gameDto.topics.orEmpty(),
                            challenges = gameDto.challenges.orEmpty(),
                            howToPlay = howTo,
                            rawKind = rawGameKind,
                            isSupported = resolvedGameKind != null
                        ),
                        guide = guideObj,
                        durationTargetSec = dto.durationTargetSec,
                        focusMetrics = dto.focusMetrics.orEmpty(),
                        unlockAfterScore = dto.unlockAfterScore,
                        xpReward = dto.xpReward,
                        badge = dto.badge.orEmpty()
                    )
                }
                .sortedBy { it.level }

            val mappedTaskBadges = linkedMapOf<PlayTaskType, String>()
            playDto.taskBadgeIds.orEmpty().forEach { (rawType, badgeId) ->
                PlayTaskType.fromKeyOrNull(rawType)?.let { taskType ->
                    mappedTaskBadges[taskType] = badgeId
                }
            }

            SharedContentBundle(
                status = ContentBundleStatus.LOADED,
                rejected = false,
                rejectionReason = null,
                version = version,
                flashLessons = flashLessons,
                orderedLearnLessons = orderedLearnLessons,
                legacyAliases = aliases,
                playLevels = playLevels,
                playerRanks = rawRanks,
                streakMultipliers = resolvedStreakMultipliers,
                milestoneBadges = resolvedMilestoneBadges,
                taskBadgeIds = mappedTaskBadges,
                allBadges = rawBadges,
                scoringConfig = parsedScoringConfig,
                scoringMetadata = scoringMeta,
                compatibilityIssues = issues
            )
        } catch (t: Throwable) {
            rejectWithCode(
                domain = "version",
                itemId = "shared-content-bundle",
                code = CompatibilityIssueCode.INVALID_CONTENT_FORMAT,
                rawValue = t::class.simpleName ?: "ParseError",
                reason = "Malformed shared content entry: ${t.message ?: t::class.simpleName}"
            )
        }
    }

    private fun rejectBundle(
        status: ContentBundleStatus,
        reason: String,
        issues: List<ContentCompatibilityIssue>,
        previousCompatible: SharedContentBundle?
    ): SharedContentBundle {
        if (previousCompatible != null && !previousCompatible.rejected) {
            return previousCompatible.copy(
                status = ContentBundleStatus.RETAINED_FALLBACK,
                rejected = true,
                rejectionReason = reason,
                compatibilityIssues = issues
            )
        }
        return SharedContentBundle(
            status = status,
            rejected = true,
            rejectionReason = reason,
            version = SharedContentVersionManifest(
                schemaVersion = ANDROID_SUPPORTED_SCHEMA_VERSION,
                contentVersion = "0.0.0",
                supportedMajorVersions = ANDROID_SUPPORTED_MAJOR_VERSIONS.toList(),
                learnLessonCount = 0,
                playLevelCount = 0,
                badgeCount = 0,
                rankCount = 0
            ),
            flashLessons = emptyList(),
            orderedLearnLessons = emptyList(),
            legacyAliases = emptyMap(),
            playLevels = emptyList(),
            playerRanks = emptyList(),
            streakMultipliers = DEFAULT_STREAK_MULTIPLIERS,
            milestoneBadges = DEFAULT_MILESTONE_BADGES,
            taskBadgeIds = emptyMap(),
            allBadges = emptyList(),
            scoringConfig = DEFAULT_PLAY_SCORING_CONFIG,
            scoringMetadata = null,
            compatibilityIssues = issues
        )
    }

    private fun sanitizeScoringConfig(raw: PlayScoringConfig): PlayScoringConfig {
        val def = DEFAULT_PLAY_SCORING_CONFIG
        // Gson can bypass Kotlin non-null defaults when JSON sections are omitted.
        val voice = raw.voice ?: def.voice
        val stars = raw.stars ?: def.stars
        val breakdown = raw.breakdown ?: def.breakdown
        val quiz = raw.quiz ?: def.quiz
        val xp = raw.xp ?: def.xp
        val minSec = breakdown.minTargetSeconds.coerceAtLeast(1)
        val maxSec = breakdown.maxTargetSeconds.coerceAtLeast(minSec)
        return PlayScoringConfig(
            schemaVersion = raw.schemaVersion,
            contentVersion = raw.contentVersion ?: def.contentVersion,
            voice = VoiceScoringConfig(
                rmsThreshold = if (voice.rmsThreshold.isFinite() && voice.rmsThreshold >= 0.0) voice.rmsThreshold else def.voice.rmsThreshold,
                fillerWords = voice.fillerWords?.map { it.lowercase() }?.takeIf { it.isNotEmpty() } ?: def.voice.fillerWords
            ),
            stars = StarThresholdsConfig(
                oneStarDelta = stars.oneStarDelta.coerceAtLeast(0),
                twoStarDelta = stars.twoStarDelta.coerceAtLeast(stars.oneStarDelta.coerceAtLeast(0)),
                threeStarDelta = stars.threeStarDelta.coerceAtLeast(stars.twoStarDelta.coerceAtLeast(0))
            ),
            breakdown = BreakdownScoringConfig(
                minTargetSeconds = minSec,
                maxTargetSeconds = maxSec,
                warmupWeight = if (breakdown.warmupWeight.isFinite() && breakdown.warmupWeight >= 0.0) breakdown.warmupWeight else def.breakdown.warmupWeight,
                speakingWeight = if (breakdown.speakingWeight.isFinite() && breakdown.speakingWeight >= 0.0) breakdown.speakingWeight else def.breakdown.speakingWeight,
                challengesWeight = if (breakdown.challengesWeight.isFinite() && breakdown.challengesWeight >= 0.0) breakdown.challengesWeight else def.breakdown.challengesWeight,
                lowSpeakingPromptRatio = if (breakdown.lowSpeakingPromptRatio.isFinite()) breakdown.lowSpeakingPromptRatio.coerceIn(0.0, 1.0) else def.breakdown.lowSpeakingPromptRatio,
                defaultPostureCheckpointCount = breakdown.defaultPostureCheckpointCount.coerceAtLeast(1)
            ),
            quiz = QuizScoringConfig(
                timerSeconds = quiz.timerSeconds.coerceAtLeast(1),
                lives = quiz.lives.coerceAtLeast(1),
                baseWeight = if (quiz.baseWeight.isFinite() && quiz.baseWeight >= 0.0) quiz.baseWeight else def.quiz.baseWeight,
                maxStreakBonus = if (quiz.maxStreakBonus.isFinite() && quiz.maxStreakBonus >= 0.0) quiz.maxStreakBonus else def.quiz.maxStreakBonus,
                streakBonusPerHit = if (quiz.streakBonusPerHit.isFinite() && quiz.streakBonusPerHit >= 0.0) quiz.streakBonusPerHit else def.quiz.streakBonusPerHit,
                maxPointsBonus = if (quiz.maxPointsBonus.isFinite() && quiz.maxPointsBonus >= 0.0) quiz.maxPointsBonus else def.quiz.maxPointsBonus,
                pointsPerBonusStep = quiz.pointsPerBonusStep.coerceAtLeast(1)
            ),
            xp = XpScoringConfig(
                replayStarImprovementMultiplier = if (xp.replayStarImprovementMultiplier.isFinite() && xp.replayStarImprovementMultiplier >= 0.0) xp.replayStarImprovementMultiplier else def.xp.replayStarImprovementMultiplier,
                replayScoreImprovementMultiplier = if (xp.replayScoreImprovementMultiplier.isFinite() && xp.replayScoreImprovementMultiplier >= 0.0) xp.replayScoreImprovementMultiplier else def.xp.replayScoreImprovementMultiplier,
                dailyReflectionBaseXp = xp.dailyReflectionBaseXp.coerceAtLeast(0),
                dailyReflectionScoreBonusThreshold = xp.dailyReflectionScoreBonusThreshold.coerceIn(0, 100),
                dailyReflectionScoreBonusMultiplier = if (xp.dailyReflectionScoreBonusMultiplier.isFinite() && xp.dailyReflectionScoreBonusMultiplier >= 0.0) xp.dailyReflectionScoreBonusMultiplier else def.xp.dailyReflectionScoreBonusMultiplier,
                zeroFillersScoreThreshold = xp.zeroFillersScoreThreshold.coerceIn(0, 100)
            )
        )
    }

    private fun parseCard(
        lessonId: String,
        cardObj: JsonObject,
        issues: MutableList<ContentCompatibilityIssue>
    ): LessonCard {
        val kind = cardObj.get("kind")?.takeIf { !it.isJsonNull }?.asString ?: ""
        return when (kind) {
            "hook" -> LessonCard.Hook(cardObj.get("text")?.asString ?: "")
            "concept" -> LessonCard.Concept(cardObj.get("text")?.asString ?: "")
            "flip" -> LessonCard.Flip(
                question = cardObj.get("question")?.asString ?: "",
                answer = cardObj.get("answer")?.asString ?: ""
            )
            "saythis" -> LessonCard.SayThis(
                dont = cardObj.get("dont")?.asString ?: "",
                say = cardObj.get("say")?.asString ?: ""
            )
            "quiz" -> {
                val options = cardObj.getAsJsonArray("options")?.map { it.asString } ?: emptyList()
                val answerIndex = cardObj.get("answerIndex")?.asInt ?: 0
                LessonCard.Quiz(
                    question = cardObj.get("question")?.asString ?: "",
                    options = options,
                    answerIndex = answerIndex
                )
            }
            "tryit" -> LessonCard.TryIt(cardObj.get("task")?.asString ?: "")
            "recap" -> LessonCard.Recap(cardObj.get("text")?.asString ?: "")
            else -> {
                issues.add(
                    ContentCompatibilityIssue(
                        domain = "learn",
                        itemId = lessonId,
                        code = CompatibilityIssueCode.UNSUPPORTED_CARD_KIND,
                        rawValue = kind,
                        fallbackApplied = "LessonCard.Unsupported"
                    )
                )
                val fallback = cardObj.get("text")?.takeIf { !it.isJsonNull }?.asString
                    ?: cardObj.get("task")?.takeIf { !it.isJsonNull }?.asString
                    ?: cardObj.get("question")?.takeIf { !it.isJsonNull }?.asString
                    ?: "Update the app to view this new lesson card."
                LessonCard.Unsupported(rawKind = kind, fallbackText = fallback)
            }
        }
    }
}
