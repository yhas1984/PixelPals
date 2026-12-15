package com.pixelpals.app.feature.onboarding

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.setFragmentResult
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy
import com.pixelpals.app.feature.home.CompanionPreferences

/**
 * Full-screen first-run companion carousel. One pet per page, animated with
 * its existing sprite (gentle bob and breathing; the artwork itself is never
 * redrawn). Adoption is reported through the Fragment Result API so the home
 * screen keeps owning persistence exactly as before.
 */
class CompanionCarouselDialogFragment : DialogFragment() {

    private var currentPage: Int = 0
    private var adoptButton: Button? = null
    private var dots: LinearLayout? = null
    private var recycler: RecyclerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, android.R.style.Theme_Material_NoActionBar)
        isCancelable = false
        currentPage = OnboardingCarouselPolicy.clampPage(
            savedInstanceState?.getInt(STATE_PAGE) ?: 0,
        )
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return super.onCreateDialog(savedInstanceState).apply {
            setCanceledOnTouchOutside(false)
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_onboarding_carousel, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val reducedMotion = CompanionPreferences(requireContext()).reducedMotion
        adoptButton = view.findViewById(R.id.onboarding_adopt_button)
        dots = view.findViewById(R.id.onboarding_dots)

        val list = view.findViewById<RecyclerView>(R.id.onboarding_carousel)
        recycler = list
        list.layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        list.adapter = PetPageAdapter(reducedMotion)
        list.setHasFixedSize(true)
        PagerSnapHelper().attachToRecyclerView(list)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val manager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val first = manager.findFirstVisibleItemPosition()
                if (first == RecyclerView.NO_POSITION) return
                val child = manager.findViewByPosition(first) ?: return
                val page = OnboardingCarouselPolicy.pageForOffset(
                    offsetPx = first * child.width - child.left,
                    pageWidthPx = child.width,
                )
                if (page != currentPage) {
                    currentPage = page
                    renderChrome()
                }
            }
        })
        if (currentPage > 0) list.scrollToPosition(currentPage)

        adoptButton?.setOnClickListener {
            val pet = OnboardingCarouselPolicy.petAt(currentPage)
            setFragmentResult(RESULT_KEY, bundleOf(RESULT_PET to pet.name))
            dismiss()
        }
        renderChrome()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_PAGE, currentPage)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        recycler?.adapter = null
        recycler = null
        adoptButton = null
        dots = null
        super.onDestroyView()
    }

    private fun renderChrome() {
        val pet = OnboardingCarouselPolicy.petAt(currentPage)
        adoptButton?.text = getString(R.string.onboarding_adopt, getString(pet.displayNameResId))
        val container = dots ?: return
        container.removeAllViews()
        val size = resources.getDimensionPixelSize(R.dimen.onboarding_dot_size)
        val gap = resources.getDimensionPixelSize(R.dimen.onboarding_dot_gap)
        OnboardingCarouselPolicy.pages.indices.forEach { index ->
            val dot = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = gap
                    marginEnd = gap
                }
                setBackgroundResource(
                    if (index == currentPage) R.drawable.onboarding_dot_selected
                    else R.drawable.onboarding_dot,
                )
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            container.addView(dot)
        }
        container.contentDescription = getString(
            R.string.onboarding_page_indicator,
            currentPage + 1,
            OnboardingCarouselPolicy.pages.size,
        )
    }

    private inner class PetPageAdapter(
        private val reducedMotion: Boolean,
    ) : RecyclerView.Adapter<PetPageAdapter.Holder>() {

        override fun getItemCount(): Int = OnboardingCarouselPolicy.pages.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_onboarding_pet, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.bind(OnboardingCarouselPolicy.petAt(position), position)
        }

        override fun onViewRecycled(holder: Holder) {
            holder.stopAnimation()
            super.onViewRecycled(holder)
        }

        override fun onViewDetachedFromWindow(holder: Holder) {
            holder.stopAnimation()
            super.onViewDetachedFromWindow(holder)
        }

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            private val artwork: ImageView = view.findViewById(R.id.onboarding_pet_artwork)
            private val shadow: View = view.findViewById(R.id.onboarding_pet_shadow)
            private val name: TextView = view.findViewById(R.id.onboarding_pet_name)
            private val personality: TextView = view.findViewById(R.id.onboarding_pet_personality)
            private var animator: ObjectAnimator? = null

            fun bind(pet: PetType, position: Int) {
                stopAnimation()
                // Existing sprite, untouched. If it ever fails to load the
                // page still works with the name and personality text.
                try {
                    artwork.setImageResource(pet.spriteResId)
                } catch (_: Exception) {
                    artwork.setImageDrawable(null)
                }
                val petName = itemView.context.getString(pet.displayNameResId)
                val phrase = itemView.context.getString(personalityResId(pet))
                name.text = petName
                personality.text = phrase
                artwork.contentDescription = itemView.context.getString(
                    R.string.onboarding_pet_description,
                    petName,
                    phrase,
                    position + 1,
                    OnboardingCarouselPolicy.pages.size,
                )
                itemView.contentDescription = artwork.contentDescription
                if (!reducedMotion) startAnimation()
            }

            private fun startAnimation() {
                val bob = resources.getDimension(R.dimen.onboarding_bob_distance)
                animator = ObjectAnimator.ofPropertyValuesHolder(
                    artwork,
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -bob, 0f),
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.03f, 1f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 0.98f, 1f),
                ).apply {
                    duration = BOB_DURATION_MS
                    repeatCount = ObjectAnimator.INFINITE
                    interpolator = AccelerateDecelerateInterpolator()
                    start()
                }
                shadow.animate().scaleX(0.85f).alpha(0.55f)
                    .setDuration(BOB_DURATION_MS / 2)
                    .withEndAction {
                        shadow.animate().scaleX(1f).alpha(1f)
                            .setDuration(BOB_DURATION_MS / 2).start()
                    }.start()
            }

            fun stopAnimation() {
                animator?.cancel()
                animator = null
                artwork.translationY = 0f
                artwork.scaleX = 1f
                artwork.scaleY = 1f
                shadow.animate().cancel()
                shadow.scaleX = 1f
                shadow.alpha = 1f
            }
        }
    }

    companion object {
        const val TAG: String = "companion_carousel"
        const val RESULT_KEY: String = "onboarding_carousel_result"
        const val RESULT_PET: String = "onboarding_carousel_pet"
        private const val STATE_PAGE: String = "onboarding_carousel_page"
        private const val BOB_DURATION_MS: Long = 2_400L

        fun personalityResId(pet: PetType): Int = when (pet) {
            PetType.BLOOP -> R.string.onboarding_personality_bloop
            PetType.NUBE_MICHI -> R.string.onboarding_personality_nube_michi
            PetType.JELLY -> R.string.onboarding_personality_jelly
            PetType.CORGI -> R.string.onboarding_personality_corgi
            PetType.GINGER -> R.string.onboarding_personality_ginger
            PetType.PATITO -> R.string.onboarding_personality_patito
            PetType.MOKI -> R.string.onboarding_personality_moki
            else -> pet.descriptionResId
        }
    }
}
