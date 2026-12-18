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
    UNSUPPORTED_CARD_KIND,
    UNSUPPORTED_GAME_KIND,
    UNSUPPORTED_TASK_TYPE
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
    val reason: String? = null
)

data class SharedContentBundle(
    val version: SharedContentVersionManifest,
    val flashLessons: List<FlashLesson>,
    val orderedLearnLessons: List<FlashLesson>,
    val legacyAliases: Map<String, String>,
    val playLevels: List<PlayLevel>,
    val playerRanks: List<PlayerRank>,
    val taskBadgeIds: Map<PlayTaskType, String>,
    val allBadges: List<GamificationBadge>,
    val compatibilityIssues: List<ContentCompatibilityIssue>
)

private data class LearnCatalogDto(
    val schemaVersion: Int = 1,
    val contentVersion: String = "1.0.0",
    val lessons: List<LessonDto> = emptyList(),
    val legacyRouteAliases: List<LegacyAliasDto> = emptyList()
)

private data class LegacyAliasDto(
    val legacyId: String,
    val canonicalId: String
)

private data class LessonDto(
    val id: String,
    val title: String,
    val legacyLearnId: String? = null,
    val level: String = "easy",
    val minutes: Int = 3,
    val playLevelId: String,
    val playLevelNumber: Int,
    val flashOrder: Int = 0,
    val cards: List<JsonObject> = emptyList()
)

private data class PlayCatalogDto(
    val schemaVersion: Int = 1,
    val contentVersion: String = "1.0.0",
    val gameHowTo: Map<String, String> = emptyMap(),
    val levels: List<PlayLevelDto> = emptyList(),
    val badges: List<GamificationBadge> = emptyList(),
    val taskBadgeIds: Map<String, String> = emptyMap()
)

private data class PlayTaskDto(
    val type: String,
    val durationSec: Int,
    val title: String,
    val instruction: String
)

private data class PlayGameDto(
    val kind: String,
    val label: String,
    val summary: String,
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
    val id: String,
    val level: Int,
    val title: String,
    val tagline: String,
    val category: String,
    val difficulty: Int,
    val prompt: String,
    val task: PlayTaskDto,
    val game: PlayGameDto,
    val guide: PlayGuide,
    val durationTargetSec: Int,
    val focusMetrics: List<String> = emptyList(),
    val unlockAfterScore: Int,
    val xpReward: Int,
    val badge: String
)

private data class ProgressionConfigDto(
    val schemaVersion: Int = 1,
    val contentVersion: String = "1.0.0",
    val playerRanks: List<PlayerRank> = emptyList()
)

object SharedContentCatalog {
    private val gson = Gson()
    private const val ASSETS_PREFIX = "shared-content"

    @Volatile
    private var appAssets: AssetManager? = null

    @Volatile
    private var cachedBundle: SharedContentBundle? = null

    fun initialize(context: Context) {
        appAssets = context.applicationContext.assets
        synchronized(this) {
            if (cachedBundle == null) {
                cachedBundle = loadFromAssets(appAssets!!)
            }
        }
    }

    val bundle: SharedContentBundle
        get() {
            cachedBundle?.let { return it }
            return synchronized(this) {
                cachedBundle ?: run {
                    val loaded = appAssets?.let { loadFromAssets(it) } ?: loadFromClasspath()
                    cachedBundle = loaded
                    loaded
                }
            }
        }

    fun checkVersionCompatibility(
        schemaVersion: Int,
        contentVersion: String
    ): VersionCompatibilityResult {
        val parts = contentVersion.trim().split(".")
        val major = if (parts.size == 3 && parts.all { p -> p.isNotEmpty() && p.all { it.isDigit() } }) {
            parts[0].toIntOrNull()
        } else {
            null
        }
        if (major == null) {
            return VersionCompatibilityResult(
                compatible = false,
                majorVersion = null,
                reason = "Invalid semantic contentVersion \"$contentVersion\"."
            )
        }
        if (!ANDROID_SUPPORTED_MAJOR_VERSIONS.contains(major)) {
            return VersionCompatibilityResult(
                compatible = false,
                majorVersion = major,
                reason = "Unsupported content major version $major (Android supports $ANDROID_SUPPORTED_MAJOR_VERSIONS)."
            )
        }
        if (schemaVersion > ANDROID_SUPPORTED_SCHEMA_VERSION) {
            return VersionCompatibilityResult(
                compatible = false,
                majorVersion = major,
                reason = "Unsupported schemaVersion $schemaVersion (Android supports <= $ANDROID_SUPPORTED_SCHEMA_VERSION)."
            )
        }
        return VersionCompatibilityResult(compatible = true, majorVersion = major)
    }

    fun loadFromAssets(assetManager: AssetManager): SharedContentBundle {
        fun readAsset(rel: String): String =
            assetManager.open("$ASSETS_PREFIX/$rel").bufferedReader(Charsets.UTF_8).use { it.readText() }

        return parseFromJson(
            versionJson = readAsset("version.json"),
            learnJson = readAsset("learn/lessons.json"),
            playJson = readAsset("play/levels.json"),
            progressionJson = readAsset("scoring/progression.json")
        )
    }

    fun loadFromClasspath(classLoader: ClassLoader = SharedContentCatalog::class.java.classLoader!!): SharedContentBundle {
        fun readResource(rel: String): String {
            val stream = classLoader.getResourceAsStream("$ASSETS_PREFIX/$rel")
                ?: throw IllegalStateException("Missing classpath resource: $ASSETS_PREFIX/$rel")
            return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }

        return parseFromJson(
            versionJson = readResource("version.json"),
            learnJson = readResource("learn/lessons.json"),
            playJson = readResource("play/levels.json"),
            progressionJson = readResource("scoring/progression.json")
        )
    }

    fun parseFromJson(
        versionJson: String,
        learnJson: String,
        playJson: String,
        progressionJson: String
    ): SharedContentBundle {
        val issues = mutableListOf<ContentCompatibilityIssue>()

        val version = gson.fromJson(versionJson, SharedContentVersionManifest::class.java)
        val learnDto = gson.fromJson(learnJson, LearnCatalogDto::class.java)
        val playDto = gson.fromJson(playJson, PlayCatalogDto::class.java)
        val progressionDto = gson.fromJson(progressionJson, ProgressionConfigDto::class.java)

        val versionCheck = checkVersionCompatibility(version.schemaVersion, version.contentVersion)
        if (!versionCheck.compatible) {
            issues.add(
                ContentCompatibilityIssue(
                    domain = "version",
                    itemId = "version.json",
                    code = CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                    rawValue = "${version.schemaVersion}:${version.contentVersion}",
                    fallbackApplied = versionCheck.reason ?: "best-effort-parse"
                )
            )
        }
        val learnVersionCheck = checkVersionCompatibility(learnDto.schemaVersion, learnDto.contentVersion)
        if (!learnVersionCheck.compatible) {
            issues.add(
                ContentCompatibilityIssue(
                    domain = "version",
                    itemId = "learn/lessons.json",
                    code = CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                    rawValue = "${learnDto.schemaVersion}:${learnDto.contentVersion}",
                    fallbackApplied = learnVersionCheck.reason ?: "best-effort-parse"
                )
            )
        }
        val playVersionCheck = checkVersionCompatibility(playDto.schemaVersion, playDto.contentVersion)
        if (!playVersionCheck.compatible) {
            issues.add(
                ContentCompatibilityIssue(
                    domain = "version",
                    itemId = "play/levels.json",
                    code = CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
                    rawValue = "${playDto.schemaVersion}:${playDto.contentVersion}",
                    fallbackApplied = playVersionCheck.reason ?: "best-effort-parse"
                )
            )
        }

        val parsedLearnPairs = learnDto.lessons.map { dto ->
            val cards = dto.cards.map { cardObj -> parseCard(dto.id, cardObj, issues) }
            val flashLesson = FlashLesson(
                id = dto.id,
                title = dto.title,
                level = LessonLevel.fromKey(dto.level),
                minutes = dto.minutes,
                playLevelId = dto.playLevelId,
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
        learnDto.legacyRouteAliases.forEach { alias ->
            aliases[alias.legacyId] = alias.canonicalId
        }

        val playLevels = playDto.levels
            .map { dto ->
                val resolvedTaskType = PlayTaskType.fromKeyOrNull(dto.task.type) ?: run {
                    issues.add(
                        ContentCompatibilityIssue(
                            domain = "play",
                            itemId = dto.id,
                            code = CompatibilityIssueCode.UNSUPPORTED_TASK_TYPE,
                            rawValue = dto.task.type,
                            fallbackApplied = "clarity"
                        )
                    )
                    PlayTaskType.CLARITY
                }

                val resolvedGameKind = GameKind.fromKeyOrNull(dto.game.kind)
                if (resolvedGameKind == null) {
                    issues.add(
                        ContentCompatibilityIssue(
                            domain = "play",
                            itemId = dto.id,
                            code = CompatibilityIssueCode.UNSUPPORTED_GAME_KIND,
                            rawValue = dto.game.kind,
                            fallbackApplied = "UNSUPPORTED->guided-practice"
                        )
                    )
                }

                val safeKind = resolvedGameKind ?: GameKind.UNSUPPORTED
                val safeCamera = CameraMode.fromKeyOrNull(dto.game.camera) ?: CameraMode.NONE
                val howTo = dto.game.howToPlay ?: playDto.gameHowTo[dto.game.kind] ?: ""

                PlayLevel(
                    id = dto.id,
                    level = dto.level,
                    title = dto.title,
                    tagline = dto.tagline,
                    category = dto.category,
                    difficulty = dto.difficulty,
                    prompt = dto.prompt,
                    task = PlayTask(
                        type = resolvedTaskType,
                        durationSec = dto.task.durationSec,
                        title = dto.task.title,
                        instruction = dto.task.instruction
                    ),
                    game = PlayGame(
                        kind = safeKind,
                        label = dto.game.label,
                        summary = dto.game.summary,
                        camera = safeCamera,
                        needsMic = dto.game.needsMic,
                        speakSeconds = dto.game.speakSeconds,
                        phrases = dto.game.phrases.orEmpty(),
                        quiz = dto.game.quiz.orEmpty(),
                        order = dto.game.order.orEmpty(),
                        choices = dto.game.choices.orEmpty(),
                        prompt = dto.game.prompt,
                        fillers = dto.game.fillers,
                        emotions = dto.game.emotions.orEmpty(),
                        topics = dto.game.topics.orEmpty(),
                        challenges = dto.game.challenges.orEmpty(),
                        howToPlay = howTo,
                        rawKind = dto.game.kind,
                        isSupported = resolvedGameKind != null
                    ),
                    guide = dto.guide,
                    durationTargetSec = dto.durationTargetSec,
                    focusMetrics = dto.focusMetrics,
                    unlockAfterScore = dto.unlockAfterScore,
                    xpReward = dto.xpReward,
                    badge = dto.badge
                )
            }
            .sortedBy { it.level }

        val mappedTaskBadges = linkedMapOf<PlayTaskType, String>()
        playDto.taskBadgeIds.forEach { (rawType, badgeId) ->
            PlayTaskType.fromKeyOrNull(rawType)?.let { taskType ->
                mappedTaskBadges[taskType] = badgeId
            }
        }

        return SharedContentBundle(
            version = version,
            flashLessons = flashLessons,
            orderedLearnLessons = orderedLearnLessons,
            legacyAliases = aliases,
            playLevels = playLevels,
            playerRanks = progressionDto.playerRanks,
            taskBadgeIds = mappedTaskBadges,
            allBadges = playDto.badges,
            compatibilityIssues = issues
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
