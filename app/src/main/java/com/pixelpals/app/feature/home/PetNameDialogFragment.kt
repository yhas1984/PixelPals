package com.pixelpals.app.feature.home

import android.app.Dialog
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.util.TypedValue
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Optional pet naming. For a newly adopted pet it first asks whether to change
 * the default species name ("Dejarlo como Corgi" goes straight back to Home);
 * only "Cambiar" opens the name field. Renaming from Home opens the field directly.
 * The pet identity and uncommitted draft belong to the dialog, including after
 * recreation.
 */
class PetNameDialogFragment : DialogFragment() {
    private var nameInput: EditText? = null
    private var saving: Boolean = false

    private val mode: Int get() = requireArguments().getInt(MODE, MODE_RENAME)
    private val isNewPetPrompt: Boolean get() = mode == MODE_NEW_PROMPT
    private val isNewPetEntry: Boolean get() = mode == MODE_NEW_NAME
    private val pet: PetType get() = PetType.valueOf(requireNotNull(requireArguments().getString(PET)))

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context = requireContext()
        val petType: PetType = pet
        val defaultName: String = getString(petType.displayNameResId)
        if (isNewPetPrompt) {
            return AlertDialog.Builder(context)
                .setTitle(R.string.home_name_new_title)
                .setMessage(getString(R.string.home_name_new_prompt_message, defaultName))
                .setNegativeButton(getString(R.string.home_keep_default_name, defaultName), null)
                .setPositiveButton(R.string.home_name_change_yes, null)
                .create()
        }
        val input = EditText(context).apply {
            id = R.id.petNameDraft
            hint = if (isNewPetEntry) defaultName else getString(R.string.home_name_hint)
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(24))
            imeOptions = EditorInfo.IME_ACTION_DONE
            setText(savedInstanceState?.getString(DRAFT) ?: requireArguments().getString(DRAFT).orEmpty())
            setSelection((savedInstanceState?.getInt("cursor", length()) ?: length()).coerceIn(0, length()))
            val horizontal = HomeUi.dp(context, 24)
            setPadding(
                horizontal,
                HomeUi.dp(context, if (isNewPetEntry) 8 else 16),
                horizontal,
                HomeUi.dp(context, if (isNewPetEntry) 4 else 16),
            )
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int): Unit = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int): Unit = Unit
                override fun afterTextChanged(s: Editable?) {
                    error = null
                    updatePositiveEnabled()
                }
            })
        }
        nameInput = input
        val content: android.view.View = if (isNewPetEntry) {
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                addView(
                    input,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
                addView(
                    TextView(context).apply {
                        id = R.id.petNameHelp
                        text = getString(R.string.home_name_new_help)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                        setLineSpacing(0f, 1.15f)
                        setPadding(
                            HomeUi.dp(context, 24),
                            0,
                            HomeUi.dp(context, 24),
                            HomeUi.dp(context, 12),
                        )
                    },
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
            }
        } else {
            input
        }
        val negative = if (isNewPetEntry) {
            getString(R.string.home_keep_default_name, defaultName)
        } else {
            getString(android.R.string.cancel)
        }
        return AlertDialog.Builder(context)
            .setTitle(if (isNewPetEntry) getString(R.string.home_name_entry_title, defaultName) else getString(R.string.home_rename))
            .setView(content)
            .setNegativeButton(negative, null)
            .setPositiveButton(R.string.home_save_name, null)
            .create()
    }

    override fun onStart() {
        super.onStart()
        val alertDialog: AlertDialog = requireDialog() as AlertDialog
        if (isNewPetPrompt) {
            alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { openNameEntry() }
            return
        }
        alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { saveName() }
        nameInput?.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { saveName(); true } else false
        }
        setSaving(saving)
        updatePositiveEnabled()
    }

    /** "Cambiar" on the new-pet prompt: replace the question with the name field. */
    private fun openNameEntry() {
        val manager = parentFragmentManager
        manager.beginTransaction().remove(this).commitNowAllowingStateLoss()
        createForNewPetName(pet).show(manager, TAG)
    }

    private fun canSave(): Boolean =
        !isNewPetEntry || nameInput?.text?.toString()?.trim()?.isNotEmpty() == true

    private fun updatePositiveEnabled() {
        if (saving || isNewPetPrompt) return
        val positive = (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE) ?: return
        positive.isEnabled = canSave()
    }

    private fun saveName() {
        if (saving || isNewPetPrompt) return
        val input: EditText = nameInput ?: return
        val name: String = input.text.toString().trim()
        if (name.isEmpty()) {
            // For a new pet the parent already stored the species name; leaving the
            // field empty means keeping it (same as "Dejarlo como X").
            if (isNewPetEntry) dismissAllowingStateLoss() else input.error = getString(R.string.home_name_empty)
            return
        }
        persistName(pet, name)
    }

    private fun persistName(petType: PetType, name: String) {
        val repository: CompanionRepository = AppServices.companions(requireContext())
        setSaving(true)
        lifecycleScope.launch {
            try {
                repository.adopt(petType, name)
                parentFragmentManager.setFragmentResult(RESULT, Bundle().apply { putString(PET, petType.name) })
                dismissAllowingStateLoss()
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { nameInput?.error = getString(R.string.home_error)
            } finally { setSaving(false) }
        }
    }

    private fun setSaving(value: Boolean) {
        saving = value
        isCancelable = !value
        nameInput?.isEnabled = !value
        (dialog as? AlertDialog)?.let {
            it.getButton(AlertDialog.BUTTON_POSITIVE)?.apply {
                isEnabled = !value && canSave()
                setText(if (value) R.string.home_saving_name else R.string.home_save_name)
            }
            it.getButton(AlertDialog.BUTTON_NEGATIVE)?.isEnabled = !value
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(DRAFT, nameInput?.text?.toString())
        outState.putInt("cursor", nameInput?.selectionStart ?: 0)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        nameInput = null
        super.onDestroyView()
    }

    companion object {
        const val TAG: String = "pet_name_dialog"
        const val RESULT: String = "pet_name_saved"
        private const val PET: String = "pet"
        private const val DRAFT: String = "draft"
        private const val MODE: String = "mode"
        private const val MODE_RENAME: Int = 0
        private const val MODE_NEW_PROMPT: Int = 1
        private const val MODE_NEW_NAME: Int = 2

        /** Rename an existing pet from Home: opens the name field directly. */
        fun create(pet: PetType, nickname: String): PetNameDialogFragment = PetNameDialogFragment().apply {
            arguments = Bundle().apply {
                putString(PET, pet.name)
                putString(DRAFT, nickname)
                putInt(MODE, MODE_RENAME)
            }
        }

        /** First step after adopting: ask whether to change the default name. */
        fun createForNewPet(pet: PetType): PetNameDialogFragment = PetNameDialogFragment().apply {
            arguments = Bundle().apply {
                putString(PET, pet.name)
                putInt(MODE, MODE_NEW_PROMPT)
            }
        }

        /** Second step after answering "Cambiar": enter the new name. */
        fun createForNewPetName(pet: PetType): PetNameDialogFragment = PetNameDialogFragment().apply {
            arguments = Bundle().apply {
                putString(PET, pet.name)
                putInt(MODE, MODE_NEW_NAME)
            }
        }
    }
}
