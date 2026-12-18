package com.yash.futureyou.data.play

import com.yash.futureyou.data.sharedcontent.SharedContentCatalog

/**
 * Delegating Play catalog backed by packaged canonical JSON assets
 * (assets/shared-content/play/levels.json and scoring/progression.json).
 */
object PlayLevelsData {
    val allLevels: List<PlayLevel>
        get() = SharedContentCatalog.bundle.playLevels

    val playerRanks: List<PlayerRank>
        get() = SharedContentCatalog.bundle.playerRanks

    val taskBadgeIds: Map<PlayTaskType, String>
        get() = SharedContentCatalog.bundle.taskBadgeIds

    val allBadges: List<GamificationBadge>
        get() = SharedContentCatalog.bundle.allBadges

    fun findById(id: String): PlayLevel? = allLevels.firstOrNull { it.id == id }

    fun findByNumber(number: Int): PlayLevel? = allLevels.firstOrNull { it.level == number }
}
