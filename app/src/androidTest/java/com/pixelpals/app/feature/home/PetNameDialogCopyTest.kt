package com.pixelpals.app.feature.home

import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Copy and choice flow of the optional pet-naming dialogs; no pet data is changed. */
@RunWith(AndroidJUnit4::class)
class PetNameDialogCopyTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun newPetPromptOffersYesOrKeepDefaultWithoutOpeningTheField() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                PetNameDialogFragment.createForNewPet(PetType.CORGI)
                    .showNow(activity.supportFragmentManager, PetNameDialogFragment.TAG)
                val prompt = dialogOf(activity)
                assertEquals(activity.getString(R.string.home_name_new_title), titleOf(prompt))
                assertEquals(
                    activity.getString(R.string.home_name_new_prompt_message, "Corgi"),
                    prompt.findViewById<TextView>(android.R.id.message)?.text?.toString(),
                )
                assertEquals(
                    activity.getString(R.string.home_keep_default_name, "Corgi"),
                    prompt.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString(),
                )
                assertEquals(
                    activity.getString(R.string.home_name_change_yes),
                    prompt.getButton(AlertDialog.BUTTON_POSITIVE).text.toString(),
                )
                assertNull("The prompt must not show a text field", prompt.findViewById<EditText>(R.id.petNameDraft))
                prompt.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                assertNull(
                    "Keeping the default name goes straight back without a second dialog",
                    activity.supportFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG),
                )
            }
        }
    }

    @Test fun answeringYesOpensTheNameFieldWithSaveDisabledUntilTyped() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                PetNameDialogFragment.createForNewPet(PetType.CORGI)
                    .showNow(activity.supportFragmentManager, PetNameDialogFragment.TAG)
                dialogOf(activity).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                activity.supportFragmentManager.executePendingTransactions()
                val entry = dialogOf(activity)
                val input = requireNotNull(entry.findViewById<EditText>(R.id.petNameDraft))
                assertEquals(
                    activity.getString(R.string.home_name_entry_title, "Corgi"),
                    titleOf(entry),
                )
                assertEquals("Corgi", input.hint.toString())
                assertEquals(
                    activity.getString(R.string.home_name_new_help),
                    entry.findViewById<TextView>(R.id.petNameHelp)?.text?.toString(),
                )
                assertEquals(
                    activity.getString(R.string.home_keep_default_name, "Corgi"),
                    entry.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString(),
                )
                val save = entry.getButton(AlertDialog.BUTTON_POSITIVE)
                assertFalse("Save must wait for a typed name", save.isEnabled)
                input.setText("   ")
                assertFalse("Whitespace does not count as a name", save.isEnabled)
                input.setText("  Copito  ")
                assertTrue("A typed name enables Save", save.isEnabled)
                entry.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                assertNull(activity.supportFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG))
            }
        }
    }

    @Test fun renameDialogKeepsItsFieldAndValidatesEmptyNamesWithFriendlyCopy() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                PetNameDialogFragment.create(PetType.CORGI, "Corgi original")
                    .showNow(activity.supportFragmentManager, PetNameDialogFragment.TAG)
                val dialog = dialogOf(activity)
                val input = requireNotNull(dialog.findViewById<EditText>(R.id.petNameDraft))
                assertEquals("Corgi original", input.text.toString())
                assertEquals(activity.getString(R.string.home_rename), titleOf(dialog))
                assertEquals(
                    activity.getString(android.R.string.cancel),
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString(),
                )
                val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                assertTrue("Renaming keeps Save available", save.isEnabled)
                input.setText("   ")
                save.performClick()
                assertTrue(dialog.isShowing)
                assertEquals(
                    activity.getString(R.string.home_name_empty),
                    input.error?.toString(),
                )
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                assertNull(activity.supportFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG))
            }
        }
    }

    private fun dialogOf(activity: MainActivity): AlertDialog {
        val fragment = activity.supportFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG) as PetNameDialogFragment
        return fragment.requireDialog() as AlertDialog
    }

    private fun titleOf(dialog: AlertDialog): String? =
        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.text?.toString()
            ?: dialog.findViewById<TextView>(android.R.id.title)?.text?.toString()
}
