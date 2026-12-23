package com.pixelpals.app.feature.growth

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.GrowthProgress
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders the shared growth card off-screen to verify the week-long goal copy,
 * progress rows and the almost-ready hint without touching user data.
 */
@RunWith(AndroidJUnit4::class)
class GrowthCardViewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target = instrumentation.targetContext
    private val start: Long = 1_700_000_000_000L
    private val allBasic: Int = GrowthRules.requiredMask(PetType.CORGI)

    private data class Rendered(
        val title: String,
        val days: String,
        val bond: String,
        val care: String,
        val hint: String,
        val hintVisible: Boolean,
        val evolveVisible: Boolean,
        val keepVisible: Boolean,
    )

    private fun render(progress: GrowthProgress, petName: String = "Corgi"): Rendered {
        var result: Rendered? = null
        instrumentation.runOnMainSync {
            val themed = ContextThemeWrapper(target, R.style.Theme_PixelPals)
            val card = GrowthCardView(themed)
            card.render(progress, petName)
            val hintView = card.findViewById<TextView>(R.id.txtGrowthHint)
            result = Rendered(
                title = card.findViewById<TextView>(R.id.txtGrowthTitle).text.toString(),
                days = card.findViewById<TextView>(R.id.txtGrowthDays).text.toString(),
                bond = card.findViewById<TextView>(R.id.txtGrowthBond).text.toString(),
                care = card.findViewById<TextView>(R.id.txtGrowthCareProgress).text.toString(),
                hint = hintView.text.toString(),
                hintVisible = hintView.visibility == View.VISIBLE,
                evolveVisible = card.findViewById<Button>(R.id.btnGrowthEvolve).visibility == View.VISIBLE,
                keepVisible = card.findViewById<Button>(R.id.btnGrowthKeepBaby).visibility == View.VISIBLE,
            )
        }
        return requireNotNull(result)
    }

    private fun progress(bond: Int = 35, mask: Int = allBasic, daysElapsed: Long = 7L): GrowthProgress =
        GrowthRules.progress(
            PetType.CORGI,
            PetStage.BABY,
            bond,
            mask,
            start,
            start + daysElapsed * GrowthRules.MILLIS_PER_DAY,
        )

    @Test fun readyCardShowsTheWeekBondAndCareAndBothActions() {
        val rendered = render(progress())
        val themed = ContextThemeWrapper(target, R.style.Theme_PixelPals)
        assertTrue(rendered.title.contains("Corgi"))
        assertEquals(themed.getString(R.string.growth_days_progress_format, 7, 7), rendered.days)
        assertEquals(themed.getString(R.string.growth_bond_progress_format, 35, 35, themed.getString(R.string.bond_stage_inseparable)), rendered.bond)
        assertEquals(themed.getString(R.string.growth_care_progress_format, 5, 5), rendered.care)
        assertFalse(rendered.hintVisible)
        assertTrue(rendered.evolveVisible)
        assertTrue(rendered.keepVisible)
    }

    @Test fun almostReadyCardShowsDaysProgressAndTimeOnlyHintWithoutActions() {
        val rendered = render(progress(daysElapsed = 6L))
        val themed = ContextThemeWrapper(target, R.style.Theme_PixelPals)
        assertEquals(themed.getString(R.string.growth_days_progress_format, 6, 7), rendered.days)
        assertTrue(rendered.hintVisible)
        assertEquals(
            themed.resources.getQuantityString(R.plurals.growth_time_only_remaining, 1, 1),
            rendered.hint,
        )
        assertFalse(rendered.evolveVisible)
        assertFalse(rendered.keepVisible)
    }

    @Test fun aWeekTogetherWithoutAllCareStillHidesTheActions() {
        val missingRest = allBasic and GrowthRules.bitFor(CareSceneAction.REST).inv()
        val rendered = render(progress(mask = missingRest))
        val themed = ContextThemeWrapper(target, R.style.Theme_PixelPals)
        assertEquals(themed.getString(R.string.growth_days_progress_format, 7, 7), rendered.days)
        assertEquals(themed.getString(R.string.growth_care_progress_format, 4, 5), rendered.care)
        assertFalse(rendered.hintVisible)
        assertFalse(rendered.evolveVisible)
        assertFalse(rendered.keepVisible)
    }
}
