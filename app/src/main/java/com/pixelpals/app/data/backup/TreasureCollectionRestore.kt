package com.pixelpals.app.data.backup

import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureBadge
import com.pixelpals.app.feature.treasure.TreasureCatalog

/**
 * Restoring treasures must never pay milestone coins again. The imported state
 * is advanced to at least the milestone reached by the imported treasures, and
 * completion fields are dropped when the collection is not complete.
 */
object TreasureCollectionRestore {
    fun normalize(
        imported: TreasureCollectionStateEntity,
        treasures: List<TreasureItem>,
    ): TreasureCollectionStateEntity {
        val discovered = TreasureCatalog.all.count { definition ->
            treasures.any { item -> item.emoji == definition.emoji && item.totalFound > 0 }
        }
        val reached = TreasureBadge.getForProgress(discovered).milestone
        val highestMilestone = TreasureBadge.entries.maxOf { it.milestone }
        val complete = discovered >= TreasureCatalog.all.size
        return imported.copy(
            id = TreasureCollectionStateEntity.SINGLETON_ID,
            lastRewardedMilestone = maxOf(imported.lastRewardedMilestone, reached)
                .coerceAtMost(highestMilestone),
            completedAt = if (complete) imported.completedAt else 0L,
            finalCollectorPetId = if (complete) imported.finalCollectorPetId else "",
        )
    }
}
