package com.pixelpals.app.feature.onboarding

import android.app.Dialog
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy
import com.pixelpals.app.feature.home.CompanionPreferences

/**
 * Full-screen first-run companion carousel. One pet per page, playing the
 * pet's real care animation (existing care_v1 atlas, never redrawn) on the
 * visible page only, with the static sprite as fallback. Adoption is
 * reported through the Fragment Result API so the home screen keeps owning
 * persistence exactly as before.
 */
class CompanionCarouselDialogFragment : DialogFragment() {

    private var currentPage: Int = 0
    private var adoptButton: Button? = null
    private var dots: LinearLayout? = null
    private var recycler: RecyclerView? = null

    // One adoption per showing: a fast double tap must not deliver twice
    // (which would adopt again and could stack a second naming dialog).
    // Deliberately not saved across recreation: if the process dies after
    // delivery, a restored carousel with a dead button would trap the user,
    // while re-adopting is guarded on the home screen.
    private var adoptionDelivered: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App theme (rounded font, day/night status bar), not the platform
        // Material theme, so the carousel looks like the rest of PixelPals.
        setStyle(STYLE_NORMAL, R.style.Theme_PixelPals_OnboardingCarousel)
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
        val window = dialog?.window ?: return
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
        )
        // Edge-to-edge over the onboarding gradient, with system bar icons
        // that stay legible in both modes: dark icons on the light cream
        // background by day, light icons on the dark background by night.
        // The root view pads itself by the system bar insets.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = !night
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_onboarding_carousel, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val baseLeft = view.paddingLeft
        val baseTop = view.paddingTop
        val baseRight = view.paddingRight
        val baseBottom = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(
                baseLeft + bars.left,
                baseTop + bars.top,
                baseRight + bars.right,
                baseBottom + bars.bottom,
            )
            WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), androidx.core.graphics.Insets.NONE)
                .build()
        }
        ViewCompat.requestApplyInsets(view)

        val reducedMotion = CompanionPreferences(requireContext()).reducedMotion
        adoptButton = view.findViewById(R.id.onboarding_adopt_button)
        dots = view.findViewById(R.id.onboarding_dots)

        val list = view.findViewById<RecyclerView>(R.id.onboarding_carousel)
        recycler = list
        list.layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        val adapter = PetPageAdapter(reducedMotion)
        adapter.activePage = currentPage
        list.adapter = adapter
        list.setHasFixedSize(true)
        PagerSnapHelper().attachToRecyclerView(list)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val manager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val first = manager.findFirstVisibleItemPosition()
                if (first == RecyclerView.NO_POSITION) return
                val child = manager.findViewByPosition(first) ?: return
                if (child.width <= 0) return
                val page = OnboardingCarouselPolicy.pageForFirstVisible(
                    firstVisible = first,
                    childLeftPx = child.left,
                    pageWidthPx = child.width,
                    isRtl = recyclerView.layoutDirection == View.LAYOUT_DIRECTION_RTL,
                )
                if (page != currentPage) {
                    currentPage = page
                    adapter.activePage = page
                    renderChrome()
                }
            }
        })
        if (currentPage > 0) list.scrollToPosition(currentPage)

        adoptButton?.setOnClickListener { button ->
            if (adoptionDelivered) return@setOnClickListener
            adoptionDelivered = true
            button.isEnabled = false
            val pet = OnboardingCarouselPolicy.petAt(currentPage)
            parentFragmentManager.setFragmentResult(RESULT_KEY, Bundle().apply { putString(RESULT_PET, pet.name) })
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
        // The dots stay visual only: each page already announces
        // "Companion N of 7", so describing them too would duplicate it.
    }

    private inner class PetPageAdapter(
        private val reducedMotion: Boolean,
    ) : RecyclerView.Adapter<PetPageAdapter.Holder>() {

        // Only the visible page loads its atlas and animates; the rest
        // stay on the static sprite, so swiping costs one animation.
        var activePage: Int = 0
            set(value) {
                if (field == value) return
                field = value
                notifyDataSetChanged()
            }

        override fun getItemCount(): Int = OnboardingCarouselPolicy.pages.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_onboarding_pet, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.bind(OnboardingCarouselPolicy.petAt(position), position, position == activePage)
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
            private val box: FrameLayout = view.findViewById(R.id.onboarding_pet_box)
            private val artwork: ImageView = view.findViewById(R.id.onboarding_pet_artwork)
            private val animation: OnboardingPetAnimationView =
                view.findViewById(R.id.onboarding_pet_animation)
            private val shadow: View = view.findViewById(R.id.onboarding_pet_shadow)
            private val name: TextView = view.findViewById(R.id.onboarding_pet_name)
            private val personality: TextView = view.findViewById(R.id.onboarding_pet_personality)

            init {
                // Shrink the artwork to the height the page really has
                // (landscape, split screen, large fonts) instead of
                // clipping the name and personality; in portrait the
                // designed size is the cap, so nothing changes there.
                itemView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    fitArtwork()
                }
            }

            private fun fitArtwork() {
                if (itemView.width <= 0 || itemView.height <= 0) return
                if (name.height <= 0 || personality.height <= 0) return
                val resources = itemView.resources
                val maxSize = resources.getDimensionPixelSize(R.dimen.onboarding_artwork_size)
                val textHeight = name.height + personality.height +
                    resources.getDimensionPixelSize(R.dimen.onboarding_pet_name_margin_top) +
                    resources.getDimensionPixelSize(R.dimen.onboarding_pet_personality_margin_top)
                val size = OnboardingCarouselPolicy.artworkSizePx(
                    availableWidthPx = itemView.width - itemView.paddingLeft - itemView.paddingRight,
                    availableHeightPx = itemView.height - itemView.paddingTop -
                        itemView.paddingBottom - textHeight,
                    maxSizePx = maxSize,
                )
                if (size <= 0 || (box.width == size && box.height == size)) return
                box.layoutParams = box.layoutParams.apply {
                    width = size
                    height = size
                }
                shadow.layoutParams = shadow.layoutParams.apply {
                    width = (size * SHADOW_WIDTH_RATIO).toInt()
                    height = (size * SHADOW_HEIGHT_RATIO).toInt()
                }
            }

            fun bind(pet: PetType, position: Int, isActivePage: Boolean) {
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
                // One TalkBack stop per page: the children are marked
                // not important for accessibility in the layout, and this
                // single description carries name, personality and place.
                itemView.contentDescription = itemView.context.getString(
                    R.string.onboarding_pet_description,
                    petName,
                    phrase,
                    position + 1,
                    OnboardingCarouselPolicy.pages.size,
                )
                itemView.post { fitArtwork() }
                // Real care animation on the visible page; the sprite
                // stays underneath as fallback until the atlas loads,
                // and forever if it cannot (or with reduced motion the
                // scene renders its still pose).
                artwork.visibility = View.VISIBLE
                animation.onAnimationReady = { artwork.visibility = View.INVISIBLE }
                animation.bind(pet, reducedMotion)
                animation.setActive(isActivePage)
            }

            fun stopAnimation() {
                animation.setActive(false)
                artwork.visibility = View.VISIBLE
            }
        }
    }

    companion object {
        const val TAG: String = "companion_carousel"
        const val RESULT_KEY: String = "onboarding_carousel_result"
        const val RESULT_PET: String = "onboarding_carousel_pet"
        private const val STATE_PAGE: String = "onboarding_carousel_page"
        // Shadow proportions of the designed 260dp artwork (150x26dp).
        private const val SHADOW_WIDTH_RATIO: Float = 150f / 260f
        private const val SHADOW_HEIGHT_RATIO: Float = 26f / 260f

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
