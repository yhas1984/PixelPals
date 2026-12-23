package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.DuckHop
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctChapter.*
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.motion.TaroPinwheel
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class InstinctStoryTest {
    @Test fun onlyCompletedChaptersAdvanceAndTheFinaleRestsSixHours() {
        val hour = 3_600_000L
        assertEquals(DISCOVERY, InstinctStory.next(null, hour))
        assertEquals(PRACTICE, InstinctStory.next("DISCOVERY:$hour", hour))
        assertEquals(CONFIDENCE, InstinctStory.next("PRACTICE:$hour", 24 * hour))
        assertNull(InstinctStory.next("CONFIDENCE:$hour", 7 * hour - 1))
        assertEquals(DISCOVERY, InstinctStory.next("CONFIDENCE:$hour", 7 * hour))
        assertEquals(DISCOVERY, InstinctStory.next("PRACTICE:$hour", 25 * hour))
    }

    @Test fun malformedOrFutureChaptersReturnToDiscovery() {
        for (invalid in listOf("end", "PRACTICE:0", "DISCOVERY:-1", "PRACTICE:200", "OTHER:3", "PRACTICE:1:2"))
            assertEquals(DISCOVERY, InstinctStory.next(invalid, 100))
    }

    @Test fun mokiNoticesThenMissesThenCatchesInBothAges() {
        for (stage in PetStage.entries) for (chapter in InstinctChapter.entries) {
            val hunt = MokiHunt(stage, chapter)
            val poses = mutableSetOf<Int>()
            var visibleAtStrike = false
            var faded = false
            while (hunt.advance(.02f)) {
                poses += hunt.frame
                if (hunt.frame == 14 && hunt.insectVisible) visibleAtStrike = true
                if (hunt.opacity > 0f && hunt.opacity < 1f) faded = true
            }
            assertEquals(chapter != DISCOVERY, 14 in poses)
            assertEquals(chapter == PRACTICE, visibleAtStrike)
            assertEquals(chapter == DISCOVERY || chapter == PRACTICE, faded)
            assertFalse(hunt.insectVisible)
        }
    }

    @Test fun taroWatchesAFlutterThenAProgressivelyStrongerSpin() {
        val duration = TaroPinwheel.WATCH
        assertEquals(48f, TaroPinwheel.angle(duration / 2f, DISCOVERY), .001f)
        for ((chapter, expected) in listOf(DISCOVERY to 0f, PRACTICE to 180f, SHARED_PRACTICE to 360f, CONFIDENCE to 540f)) {
            assertEquals(0f, TaroPinwheel.angle(0f, chapter), .001f)
            assertEquals(expected, TaroPinwheel.angle(duration + .1f, chapter), .001f)
        }
        assertEquals(190f, TaroPinwheel.angle(1f, null), .001f)
    }

    @Test fun recentPlayChangesOnlyTheMiddleEncounter() {
        assertEquals(DISCOVERY, InstinctStory.next(null, 800, true))
        assertEquals(SHARED_PRACTICE, InstinctStory.next("DISCOVERY:100", 800, true))
        assertEquals(CONFIDENCE, InstinctStory.next("SHARED_PRACTICE:100", 800))
        assertEquals(CONFIDENCE, InstinctStory.next("PRACTICE:100", 800, true))
        assertNull(InstinctStory.next("CONFIDENCE:100", 800, true))
    }

    @Test fun patitoStaysGroundedThenIncreasesHeightAndDistanceWithoutScaling() {
        for (stage in PetStage.entries) for (left in listOf(true, false)) {
            val start = if (left) 860f else 140f
            var height = -1f
            var distance = -1f
            for (chapter in InstinctChapter.entries) {
                val hop = DuckHop(start, 140f, 860f, 200f, stage, left, 120f, chapter)
                var peak = 0f
                repeat(100) {
                    hop.advance(.02f)
                    peak = maxOf(peak, hop.lift)
                    assertTrue(hop.x in 140f..860f)
                    if (chapter == DISCOVERY) {
                        assertEquals(start, hop.x, .001f)
                        assertEquals(0f, hop.lift, .001f)
                    }
                }
                assertEquals(0f, hop.lift, .001f)
                assertTrue(peak > height)
                assertTrue(kotlin.math.abs(start - hop.x) > distance)
                height = peak
                distance = kotlin.math.abs(start - hop.x)
            }
        }
    }
}
