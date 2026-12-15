package com.pixelpals.app.data.backup

import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

class TreasureCollectionRestoreTest {
    private fun treasures(count: Int): List<TreasureItem> =
        TreasureCatalog.all.take(count).map { definition -> TreasureItem(definition.emoji, 1, 1L, 1L, 1) }

    @Test
    fun `importing discovered treasures never pays milestone coins again`() {
        val normalized = TreasureCollectionRestore.normalize(
            TreasureCollectionStateEntity(),
            treasures(10),
        )
        assertEquals(10, normalized.lastRewardedMilestone)
        assertEquals(0L, normalized.completedAt)
        assertEquals("", normalized.finalCollectorPetId)
    }

    @Test
    fun `complete imported collection keeps its collector and completion time`() {
        val imported = TreasureCollectionStateEntity(
            lastRewardedMilestone = 0,
            completedAt = 1_234L,
            finalCollectorPetId = "corgi",
        )
        val normalized = TreasureCollectionRestore.normalize(imported, treasures(TreasureCatalog.all.size))
        assertEquals(19, normalized.lastRewardedMilestone)
        assertEquals(1_234L, normalized.completedAt)
        assertEquals("corgi", normalized.finalCollectorPetId)
    }

    @Test
    fun `incomplete imported collection loses stale completion fields`() {
        val imported = TreasureCollectionStateEntity(
            lastRewardedMilestone = 15,
            completedAt = 1_234L,
            finalCollectorPetId = "corgi",
        )
        val normalized = TreasureCollectionRestore.normalize(imported, treasures(4))
        assertEquals(15, normalized.lastRewardedMilestone)
        assertEquals(0L, normalized.completedAt)
        assertEquals("", normalized.finalCollectorPetId)
    }

    @Test
    fun `normalization never lowers the rewarded milestone`() {
        val imported = TreasureCollectionStateEntity(lastRewardedMilestone = 15)
        assertEquals(15, TreasureCollectionRestore.normalize(imported, treasures(5)).lastRewardedMilestone)
        assertEquals(
            19,
            TreasureCollectionRestore.normalize(
                TreasureCollectionStateEntity(lastRewardedMilestone = 100),
                emptyList(),
            ).lastRewardedMilestone,
        )
        assertEquals(
            0,
            TreasureCollectionRestore.normalize(TreasureCollectionStateEntity(), emptyList()).lastRewardedMilestone,
        )
    }
}
