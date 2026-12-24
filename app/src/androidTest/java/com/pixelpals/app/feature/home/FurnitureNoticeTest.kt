package com.pixelpals.app.feature.home

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.snackbar.Snackbar
import com.pixelpals.app.R
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class FurnitureNoticeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val Snackbar.button: TextView get() = view.findViewById(com.google.android.material.R.id.snackbar_action)
    private val Snackbar.message: String get() = view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text).text.toString()

    @Test fun directTapButtonAndFurnitureRespectEnergyForEveryPetAndStage() = runBlocking {
        for (pet in PetType.entries) for (stage in PetStage.entries) withContext(Dispatchers.Main) {
            val id = pet.name.lowercase()
            val label = "$pet $stage"
            val shelf = HomeDecorationEntity(id, "oak_shelf", 4, 2)
            val host = FrameLayout(ContextThemeWrapper(context, R.style.Theme_PixelPals)).apply { this.id = android.R.id.content }
            val room = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 81
                reviewHour = 14
                temperatureReader = { 24f }
                home = CompanionHomeEntity(id, nickname = "Miel")
                placements = listOf(shelf)
            }
            try {
                room.loadPet(pet, stage)
                val blocks = mutableListOf<FurnitureBlock>()
                room.onVisitBlocked = { blocks.add(it) }
                room.energy = 0
                room.invitationStatus = PetStatusSnapshot(id, 90, 0, 80, 90, 20, PetMood.SLEEPY, 0, 0, CareAction.REST, 0)
                assertFalse(room.visitFurniture(shelf, invited = false))
                assertTrue("$label autonomous", blocks.isEmpty())
                assertFalse(room.useSignature())
                assertFalse(room.visitFurniture(shelf))
                val spot = room.signatureSpot
                if (pet == PetType.GINGER) tap(room, GingerCatTree.TOP_X, GingerCatTree.TOP_Y)
                else tap(room, spot.x, spot.floor - spot.width * .45f)
                tap(room, HomeGrid.centerX(shelf.column), HomeGrid.centerY(shelf.row), true)
                assertEquals(label, List(4) { FurnitureBlock.ENERGY }, blocks)
                val accepted = mutableListOf<CareSceneAction>()
                val notice = room.createVisitNotice(host, blocks.first()) { accepted.add(it) }
                assertTrue(label, notice.message.contains("Miel") && notice.message.contains("35"))
                assertEquals(label, context.getString(R.string.action_rest), notice.button.text.toString())
                assertTrue(accepted.isEmpty())
                notice.button.performClick()
                assertEquals(label, listOf(CareSceneAction.REST), accepted)
                val pending = room.createVisitNotice(host, blocks.first()) { fail("Stale care for $label") }
                room.energy = 34
                assertFalse(room.useSignature())
                room.energy = 35
                room.invitationStatus = room.invitationStatus!!.copy(energy = 35)
                pending.button.performClick()
                assertTrue("$label at threshold", room.useSignature())
                assertFalse(room.useSignature())
                assertEquals(label, FurnitureBlock.VISITING, blocks.last())
            } finally { room.releasePet() }
        }
    }

    @Test fun localizedActionsCheckHealthAndCooldownAgainBeforeCare() = runBlocking {
        for (language in listOf("es","en")) withContext(Dispatchers.Main) {
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
            val local = ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_PixelPals)
            val host = FrameLayout(local).apply { id = android.R.id.content }
            val room = HomeSceneView(local).apply { reviewSeed = 1 }
            try {
                room.loadPet(PetType.GINGER, PetStage.BABY)
                val sick = PetStatusSnapshot("ginger", 30, 75, 30, 90, 10, PetMood.SLEEPY, 0, 0, CareAction.FEED, 0, PetCondition.SICK)
                room.isUnwell = true
                room.invitationStatus = sick
                fun notice(): Snackbar = room.createVisitNotice(host, requireNotNull(room.visitBlock())) { fail("Stale dose") }
                val medicine = notice()
                assertEquals(local.getString(R.string.action_medicine), medicine.button.text.toString())
                room.invitationStatus = sick.copy(medicineAvailableAt = Long.MAX_VALUE)
                medicine.button.performClick()
                assertEquals(local.getString(R.string.action_feed), notice().button.text.toString())
                room.invitationStatus = sick.copy(condition = PetCondition.RECOVERING)
                assertEquals(FurnitureBlock.RECOVERING, room.visitBlock())
                room.invitationStatus = sick.copy(condition = PetCondition.HIBERNATING)
                assertEquals(local.getString(R.string.home_visit_wake), notice().button.text.toString())
                room.invitationStatus = sick.copy(petId = "corgi")
                assertNotEquals(View.VISIBLE, notice().button.visibility)
                room.isUnwell = false
                room.invitationStatus = sick.copy(condition = PetCondition.HEALTHY, energy = 0)
                room.energy = 0
                assertEquals(if (language=="es") "Descansar" else "Rest", notice().button.text.toString())
                for (block in FurnitureBlock.entries) {
                    assertTrue(local.getString(block.message, "Miel", 0, VISIT_ENERGY).contains("Miel"))
                }
            } finally { room.releasePet() }
        }
    }

    private fun tap(room: HomeSceneView, x: Float, y: Float, hold: Boolean = false) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0, if (hold && action == MotionEvent.ACTION_UP) 2500L else 0L, action, x, y, 0)
            try { room.onTouchEvent(event) } finally { event.recycle() }
        }
    }
}
