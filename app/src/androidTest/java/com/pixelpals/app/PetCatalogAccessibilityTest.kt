package com.pixelpals.app

import android.content.Context
import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.catalog.PetCatalogItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** A11Y-1/2: large-font card labels stay single-line and TalkBack gets one summary per card. */
@RunWith(AndroidJUnit4::class)
class PetCatalogAccessibilityTest {
    private fun localizedContext(theme: Context): Context {
        val configuration = Configuration(theme.resources.configuration).apply {
            fontScale = 2f
            setLocale(Locale("es", "ES"))
        }
        return ContextThemeWrapper(theme.createConfigurationContext(configuration), R.style.Theme_PixelPals)
    }

    private fun boundCard(mode: PetCatalogMode, state: CatalogItemState): View {
        val base: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val context = localizedContext(base)
        val parent = FrameLayout(context)
        val root = LayoutInflater.from(context).inflate(R.layout.item_pet_catalog, parent, false)
        val item = PetCatalogItem(
            id = "pet-corgi",
            displayName = "Corgi",
            description = "A companion description that wraps at large text size.",
            previewResId = PetType.CORGI.spriteResId,
            petType = PetType.CORGI,
            productId = if (mode == PetCatalogMode.PREMIUM_STORE) "pet_corgi_premium" else null,
            isPremium = mode == PetCatalogMode.PREMIUM_STORE,
            state = state,
            coinPrice = if (mode == PetCatalogMode.PREMIUM_STORE) 550 else null,
        )
        PetCatalogAdapter.PetViewHolder(root).bind(PetCatalogRow(item), mode) {}
        val width = (360 * context.resources.displayMetrics.density).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        return root
    }

    @Test
    fun largeTextStoreCardKeepsActionAndStateOnOneLineWithSingleSummary() {
        val root = boundCard(PetCatalogMode.PREMIUM_STORE, CatalogItemState.LOCKED)
        val action: Button = root.findViewById(R.id.btnPetAction)
        val state: TextView = root.findViewById(R.id.txtPetState)
        val image: ImageView = root.findViewById(R.id.imgPetPreview)
        val name: TextView = root.findViewById(R.id.txtPetName)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(root.measuredWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        assertEquals("Bloqueado", state.text.toString())
        assertEquals("Unlock label must stay on one line at 200% text", 1, action.lineCount)
        assertEquals("State label must stay on one line at 200% text", 1, state.lineCount)
        assertTrue(action.contentDescription.toString().contains("Corgi"))
        assertTrue(root.contentDescription.toString().contains("Corgi"))
        assertTrue(root.contentDescription.toString().contains("Bloqueado"))
        assertNull("Preview must be decorative; summary lives on the card root", image.contentDescription)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, image.importantForAccessibility)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, name.importantForAccessibility)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, root.importantForAccessibility)
        assertTrue("Summary root must be focusable for TalkBack", root.isFocusable)
    }

    @Test
    fun selectedCompanionCardKeepsStateSingleLineAndHidesNoOpAction() {
        val root = boundCard(PetCatalogMode.SELECTION, CatalogItemState.SELECTED)
        val state: TextView = root.findViewById(R.id.txtPetState)
        val action: Button = root.findViewById(R.id.btnPetAction)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(root.measuredWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        assertEquals("Seleccionado", state.text.toString())
        assertEquals("Selected label must stay on one line at 200% text", 1, state.lineCount)
        assertEquals(View.GONE, action.visibility)
        assertTrue(root.contentDescription.toString().contains("Seleccionado"))
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, root.importantForAccessibility)
    }
}