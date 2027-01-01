package com.yash.futureyou.data.play

enum class PlayTaskType(val key: String) {
    ARTICULATION("articulation"),
    CLARITY("clarity"),
    CONVERSATION("conversation"),
    EYE_CONTACT("eye_contact"),
    VOICE("voice"),
    STRUCTURE("structure"),
    LISTENING("listening"),
    HABITS("habits"),
    STORYTELLING("storytelling"),
    HUMOR("humor"),
    COMPOSURE("composure"),
    PRESSURE("pressure");

    companion object {
        fun fromKeyOrNull(raw: String?): PlayTaskType? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

enum class GameKind(val key: String, val label: String) {
    KARAOKE("karaoke", "Karaoke reading"),
    SWIPE_QUIZ("swipe_quiz", "Swipe quiz"),
    PITCH_BUILDER("pitch_builder", "Pick & say"),
    POSTURE_HOLD("posture_hold", "Guided posture & gaze timer"),
    SAY_THREE_WAYS("say_three_ways", "Voice play"),
    DRAG_ORDER("drag_order", "Tap-to-order puzzle"),
    LISTENING_QUIZ("listening_quiz", "Listening quiz"),
    FILLER_HUNT("filler_hunt", "Filler hunt"),
    BREATHING("breathing", "Breathing game"),
    CURVEBALL("curveball", "Curveball challenge"),
    READ_ALOUD("read_aloud", "Read aloud"),
    SPOT_MISTAKE("spot_mistake", "Spot the mistake"),
    UNSUPPORTED("unsupported", "Guided practice");

    companion object {
        fun fromKeyOrNull(raw: String?): GameKind? =
            entries.firstOrNull { it != UNSUPPORTED && it.key.equals(raw, ignoreCase = true) }
    }
}

enum class CameraMode {
    NONE,
    LIVE,
    RECORD;

    companion object {
        fun fromKeyOrNull(raw: String?): CameraMode? = when (raw?.lowercase()) {
            "none" -> NONE
            "live" -> LIVE
            "record" -> RECORD
            else -> null
        }
    }
}

data class QuizItem(
    val text: String,
    val answer: Boolean,
    val explain: String
)

data class OrderItem(
    val id: String,
    val label: String,
    val hint: String
)

data class OrderRound(
    val prompt: String = "",
    val items: List<OrderItem> = emptyList()
)

data class ChoiceItem(
    val text: String,
    val correct: Boolean = false
)

data class PlayTask(
    val type: PlayTaskType,
    val durationSec: Int,
    val title: String,
    val instruction: String
)

data class PlayGame(
    val kind: GameKind,
    val label: String,
    val summary: String,
    val camera: CameraMode,
    val needsMic: Boolean,
    val speakSeconds: Int,
    val phrases: List<String> = emptyList(),
    val quiz: List<QuizItem> = emptyList(),
    val order: List<OrderItem> = emptyList(),
    val orderRounds: List<OrderRound> = emptyList(),
    val choices: List<ChoiceItem> = emptyList(),
    val prompt: String? = null,
    val fillers: String? = null,
    val emotions: List<String> = emptyList(),
    val topics: List<String> = emptyList(),
    val challenges: List<String> = emptyList(),
    val howToPlay: String = "",
    val rawKind: String = kind.key,
    val isSupported: Boolean = kind != GameKind.UNSUPPORTED
)

data class PlayGuide(
    val confidence: String,
    val steps: List<String>,
    val example: String
)

data class ScorePart(
    val label: String,
    val points: Int,
    val max: Int,
    val detail: String
)

data class ScoreBreakdown(
    val total: Int,
    val parts: List<ScorePart>
)

data class PlayLevel(
    val id: String,
    val level: Int,
    val title: String,
    val tagline: String,
    val category: String,
    val difficulty: Int,
    val prompt: String,
    val task: PlayTask,
    val game: PlayGame,
    val guide: PlayGuide,
    val durationTargetSec: Int,
    val focusMetrics: List<String>,
    val unlockAfterScore: Int,
    val xpReward: Int,
    val badge: String,
    val goal: String = "",
    /**
     * Explicit bundled narration clip for this level (e.g.
     * `audio/play/levels/kivo_level_03.wav`). Never derived positionally from the level number,
     * so a re-ordered catalog can never play another level's audio. Null/blank means silent.
     */
    val voiceAssetPath: String? = null
)

enum class LevelStatus {
    LOCKED,
    AVAILABLE,
    COMPLETED;

    fun toStorageValue(): String = name.lowercase()

    companion object {
        fun fromStorageValue(raw: String): LevelStatus = when (raw.lowercase()) {
            "completed" -> COMPLETED
            "locked" -> LOCKED
            else -> AVAILABLE
        }
    }
}

data class LevelProgress(
    val bestScore: Int = 0,
    val stars: Int = 0,
    val attempts: Int = 0,
    val status: LevelStatus = LevelStatus.AVAILABLE,
    val completedAt: String? = null
)

data class PlayerRank(
    val level: Int,
    val title: String,
    val minXp: Int,
    val maxXp: Int,
    val perk: String,
    val description: String
)

data class PlayerLevelInfo(
    val currentRank: PlayerRank,
    val nextRank: PlayerRank?,
    val level: Int,
    val totalXp: Int,
    val xpInCurrentLevel: Int,
    val xpNeededForNextLevel: Int,
    val progressPercent: Int
)

data class GamificationBadge(
    val id: String,
    val title: String,
    val category: String,
    val rarity: String,
    val description: String,
    val criteria: String
)

enum class VoiceMeterState {
    IDLE,
    ACTIVE,
    UNAVAILABLE
}

data class PlayUserState(
    val xp: Int = 0,
    val legacyBaseXp: Int = 0,
    val xpEvents: Map<String, Int> = emptyMap(),
    val badges: List<String> = emptyList(),
    val badgeDates: Map<String, String> = emptyMap(),
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: String? = null,
    val claimedSessions: Set<String> = emptySet(),
    val updatedAtEpochMs: Long = 0L,
    val pendingSync: Boolean = false
)

data class LevelResult(
    val levelId: String,
    val level: PlayLevel,
    val score: Int,
    val stars: Int,
    val xpEarned: Int,
    val badgeEarned: Boolean,
    val badgesEarned: List<String>,
    val cleared: Boolean,
    val alreadyClaimed: Boolean,
    val breakdown: ScoreBreakdown?,
    val scoreSynced: Boolean = false
)

data class LeaderboardEntry(
    val userId: String,
    val name: String,
    val score: Int,
    val stars: Int,
    val xp: Int,
    val recordedAt: String? = null
)
