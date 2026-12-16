package com.pixelpals.app

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.catalog.PetCatalogItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectedPetStateTest {
    @Test
    fun selectedPetShowsStateWithoutFakeActionButton(): Unit {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val base: Context = instrumentation.targetContext
        val selected = catalogItem("angel", "Cherub", PetType.ANGEL, true, CatalogItemState.SELECTED)
        val owned = catalogItem("corgi", "Corgi", PetType.CORGI, false, CatalogItemState.OWNED)
        var selectedButtonVisibility: Int = View.VISIBLE
        var ownedButtonVisibility: Int = View.GONE
        var selectedStateText: String = ""
        var expectedSelectedState: String = ""
        var selectedContentDescription: String = ""
        var callbackItem: PetCatalogItem? = null
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(base, R.style.Theme_PixelPals)
            val parent = RecyclerView(context).apply { layoutManager = LinearLayoutManager(context) }
            val adapter = PetCatalogAdapter(PetCatalogMode.SELECTION) { callbackItem = it }
            adapter.submitList(listOf(PetCatalogRow(selected), PetCatalogRow(owned)))
            val selectedHolder = adapter.onCreateViewHolder(parent, 0)
            adapter.onBindViewHolder(selectedHolder, 0)
            val selectedButton = selectedHolder.itemView.findViewById<Button>(R.id.btnPetAction)
            selectedButtonVisibility = selectedButton.visibility
            selectedStateText = selectedHolder.itemView.findViewById<TextView>(R.id.txtPetState).text.toString()
            expectedSelectedState = selectedHolder.itemView.context.getString(R.string.selection_selected_state)
            selectedContentDescription = selectedHolder.itemView.contentDescription.toString()
            val ownedHolder = adapter.onCreateViewHolder(parent, 0)
            adapter.onBindViewHolder(ownedHolder, 1)
            val ownedButton = ownedHolder.itemView.findViewById<Button>(R.id.btnPetAction)
            ownedButtonVisibility = ownedButton.visibility
            ownedButton.performClick()
        }
        instrumentation.waitForIdleSync()
        assertEquals(View.GONE, selectedButtonVisibility)
        assertEquals(View.VISIBLE, ownedButtonVisibility)
        assertEquals(expectedSelectedState, selectedStateText)
        assertTrue(selectedContentDescription.contains(expectedSelectedState))
        assertEquals("corgi", callbackItem?.id)
    }

    private fun catalogItem(
        id: String,
        displayName: String,
        petType: PetType,
        isPremium: Boolean,
        state: CatalogItemState,
    ): PetCatalogItem = PetCatalogItem(
        id = id,
        displayName = displayName,
        description = "$displayName description",
        previewResId = petType.spriteResId,
        petType = petType,
        productId = "pet_${id}_premium",
        isPremium = isPremium,
        state = state,
    )
}
