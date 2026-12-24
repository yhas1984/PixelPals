package com.pixelpals.app.feature.home

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class HomeLightTest {
    @Test fun everyMinuteIsBoundedAndContinuousAcrossMidnight() {
        var last = HomeLight.at(23, 59)
        for (minute in 0 until 1440) {
            val light = HomeLight.at(minute / 60, minute % 60)
            for (channel in listOf(HomeLight::darkness, HomeLight::dawn, HomeLight::sunset, HomeLight::lamps)) {
                assertTrue(channel(light) in 0f..1f)
                assertTrue("minute $minute", abs(channel(light) - channel(last)) < .026f)
            }
            assertEquals(0f, light.dawn * light.sunset, 0f)
            last = light
        }
    }

    @Test fun twilightBlendsBothWaysAndLampsComeOnBeforeDark() {
        assertSame(HomeLight.moonlit, HomeLight.at(6, 0))
        assertEquals(.5f, HomeLight.at(6, 30).darkness, .001f)
        assertTrue(HomeLight.at(8, 0).dawn > .8f)
        assertEquals(HomeLight(0f, 0f, 0f, 0f), HomeLight.at(14, 0))
        assertTrue(HomeLight.at(18, 30).sunset > .9f)
        assertTrue(HomeLight.at(18, 30).lamps > 0f)
        assertEquals(.5f, HomeLight.at(19, 30).darkness, .001f)
        assertSame(HomeLight.moonlit, HomeLight.at(20, 0))
    }
}
