package com.pixelpals.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompanionRestPreviewTest {
    @Test fun squareBoxCentresAndFitsTheActor() {
        val transform = requireNotNull(CompanionRestPreview.transform(520, 520, 1f))
        assertEquals(520f * 0.80f / 290f, transform.scale, 0.0001f)
        assertEquals(520f * 0.92f, transform.groundY, 0.0001f)
    }

    @Test fun shortBoxUsesTheSmallerSideAndKeepsTheGroundLine() {
        val transform = requireNotNull(CompanionRestPreview.transform(1000, 500, 1f))
        assertEquals(500f * 0.80f / 290f, transform.scale, 0.0001f)
        assertEquals(500f * 0.92f, transform.groundY, 0.0001f)
    }

    @Test fun speciesScaleAdjustsTheFit() {
        val normal = requireNotNull(CompanionRestPreview.transform(400, 400, 1f))
        val small = requireNotNull(CompanionRestPreview.transform(400, 400, 0.6f))
        assertEquals(normal.scale / 0.6f, small.scale, 0.0001f)
    }

    @Test fun unmeasuredBoxesHaveNoTransform() {
        assertNull(CompanionRestPreview.transform(0, 400, 1f))
        assertNull(CompanionRestPreview.transform(400, 0, 1f))
        assertNull(CompanionRestPreview.transform(400, 400, 0f))
    }

    @Test fun restPreviewRunsAtANaturalGentlePace() {
        assertEquals(0.8f, CompanionRestPreview.TEMPO, 0f)
        assertEquals(800L, CompanionRestPreview.previewDeltaMs(1_000L))
        assertEquals(26L, CompanionRestPreview.previewDeltaMs(33L))
        assertEquals(0L, CompanionRestPreview.previewDeltaMs(-5L))
    }
}
