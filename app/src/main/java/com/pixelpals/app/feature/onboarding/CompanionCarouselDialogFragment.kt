package com.pixelpals.app.feature.onboarding

import android.animation.ValueAnimator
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
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.home.CompanionPreferences

/**
 * Full-screen first-run companion carousel. One pet per page, playing that
 * pet's official BABY resting animation (the same HomeSceneView REST state used
 * in Home: rest entry, breathing and dream bubble) on the visible page only, with
 * the static baby icon as fallback. Adoption is reported through the Fragment
 * Result API so the home screen keeps owning persistence exactly as before.
 */
class CompanionCarouselDialogFragment : DialogFragment() {

    private var currentPage: Int = 0
    private var adoptButton: Button? = null
    private var dots: LinearLayout? = null
    private var recycler: RecyclerView? = null
    private var adapter: PetPageAdapter? = null
    private var scrollListener: RecyclerView.OnScrollListener? = null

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
        ViewCompat.setAccessibilityHeading(view.findViewById(R.id.onboarding_desktop_title), true)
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

        val reducedMotion = CompanionPreferences(requireContext()).reducedMotion ||
            !ValueAnimator.areAnimatorsEnabled()
        adoptButton = view.findViewById(R.id.onboarding_adopt_button)
        adoptButton?.backgroundTintList = null
        dots = view.findViewById(R.id.onboarding_dots)

        val list = view.findViewById<RecyclerView>(R.id.onboarding_carousel)
        recycler = list
        list.layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        list.itemAnimator = null
        val pageAdapter = PetPageAdapter(reducedMotion, currentPage)
        adapter = pageAdapter
        list.adapter = pageAdapter
        list.setHasFixedSize(true)
        PagerSnapHelper().attachToRecyclerView(list)
        fun selectPage(offset: Int) {
            val target: Int = OnboardingCarouselPolicy.clampPage(currentPage + offset)
            if (target == currentPage || list.scrollState != RecyclerView.SCROLL_STATE_IDLE) return
            if (reducedMotion) list.scrollToPosition(target) else list.smoothScrollToPosition(target)
        }
        view.findViewById<View>(R.id.onboarding_previous).setOnClickListener { selectPage(-1) }
        view.findViewById<View>(R.id.onboarding_next).setOnClickListener { selectPage(1) }
        val listener = object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val page = pageFromLayout(recyclerView) ?: return
                if (page != currentPage) {
                    currentPage = page
                    adapter?.setActivePage(page)
                    renderChrome()
                }
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                adoptButton?.apply {
                    isEnabled = !adoptionDelivered && newState == RecyclerView.SCROLL_STATE_IDLE
                    alpha = if (isEnabled) 1f else 0.65f
                }
                if (newState != RecyclerView.SCROLL_STATE_IDLE) return
                val page = pageFromLayout(recyclerView) ?: currentPage
                if (page != currentPage) {
                    currentPage = page
                    renderChrome()
                }
                // Re-sync after the fling settles (onScrolled normally already
                // switched the active page in place, without rebinding).
                adapter?.setActivePage(currentPage)
            }
        }
        scrollListener = listener
        list.addOnScrollListener(listener)
        if (currentPage > 0) list.scrollToPosition(currentPage)

        adoptButton?.setOnClickListener { button ->
            if (adoptionDelivered || list.scrollState != RecyclerView.SCROLL_STATE_IDLE) return@setOnClickListener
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
        recycler?.let { list ->
            scrollListener?.let { list.removeOnScrollListener(it) }
            for (index in 0 until list.childCount) {
                val holder = list.getChildViewHolder(list.getChildAt(index)) as? PetPageAdapter.Holder
                holder?.releaseAnimation()
            }
        }
        scrollListener = null
        adapter = null
        recycler?.adapter = null
        recycler = null
        adoptButton = null
        dots = null
        super.onDestroyView()
    }

    /** Nearest settled page from the RecyclerView layout, or null before measurement. */
    private fun pageFromLayout(list: RecyclerView): Int? {
        val manager = list.layoutManager as? LinearLayoutManager ?: return null
        val first = manager.findFirstVisibleItemPosition()
        if (first == RecyclerView.NO_POSITION) return null
        val child = manager.findViewByPosition(first) ?: return null
        if (child.width <= 0) return null
        return OnboardingCarouselPolicy.pageForFirstVisible(
            firstVisible = first,
            childLeftPx = child.left,
            pageWidthPx = child.width,
            isRtl = list.layoutDirection == View.LAYOUT_DIRECTION_RTL,
        )
    }

    private fun renderChrome() {
        val pet = OnboardingCarouselPolicy.petAt(currentPage)
        setArrowEnabled(R.id.onboarding_previous, currentPage > 0)
        setArrowEnabled(R.id.onboarding_next, currentPage < OnboardingCarouselPolicy.pages.lastIndex)
        adoptButton?.text = getString(R.string.onboarding_adopt, getString(pet.displayNameResId))
        val container = dots ?: return
        container.removeAllViews()
        val size = resources.getDimensionPixelSize(R.dimen.onboarding_dot_size)
        val gap = resources.getDimensionPixelSize(R.dimen.onboarding_dot_gap)
        OnboardingCarouselPolicy.pages.indices.forEach { index ->
            val dot = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(if (index == currentPage) size * 2 else size, size).apply {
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
    }

    private fun setArrowEnabled(id: Int, available: Boolean): Unit {
        view?.findViewById<View>(id)?.apply {
            isEnabled = available
            alpha = if (available) 1f else .35f
        }
    }

    private inner class PetPageAdapter(
        private val reducedMotion: Boolean,
        initialPage: Int,
    ) : RecyclerView.Adapter<PetPageAdapter.Holder>() {

        // Only the current page loads and plays its official rest animation;
        // the rest stay on the static sprite, so swiping costs one scene and
        // never triggers a full adapter rebind mid-scroll.
        var activePage: Int = OnboardingCarouselPolicy.clampPage(initialPage)
            private set

        private val holders: MutableSet<Holder> = mutableSetOf()

        fun setActivePage(page: Int) {
            val clamped: Int = OnboardingCarouselPolicy.clampPage(page)
            if (clamped == activePage) return
            activePage = clamped
            // Update attached pages in place: no notifyItemChanged / rebind
            // during a swipe, so the outgoing page pauses immediately and the
            // incoming page starts loading as soon as its page becomes current.
            holders.forEach { holder -> holder.updateActive(activePage) }
        }

        override fun getItemCount(): Int = OnboardingCarouselPolicy.pages.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_onboarding_pet, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            // A RecyclerView pool reuses holders without calling onCreateViewHolder,
            // so every bound holder must (re)join the active-page update set.
            holders.add(holder)
            holder.bind(OnboardingCarouselPolicy.petAt(position), position, position == activePage)
        }

        override fun onViewRecycled(holder: Holder) {
            holders.remove(holder)
            holder.releaseAnimation()
            super.onViewRecycled(holder)
        }

        // Do not stop the preview when a holder is temporarily detached during a
        // swipe: RecyclerView detaches and reattaches the incoming page, and the
        // wrapper itself pauses while detached and resumes from onAttachedToWindow
        // using its active state. Clearing active here left later pages (Patito,
        // Moki) on the fallback sprite forever.

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            private val box: FrameLayout = view.findViewById(R.id.onboarding_pet_box)
            private val artwork: ImageView = view.findViewById(R.id.onboarding_pet_artwork)
            private val animation: OnboardingPetAnimationView =
                view.findViewById(R.id.onboarding_pet_animation)
            private val shadow: View = view.findViewById(R.id.onboarding_pet_shadow)
            private val name: TextView = view.findViewById(R.id.onboarding_pet_name)
            private val personality: TextView = view.findViewById(R.id.onboarding_pet_personality)
            private var boundPosition: Int = RecyclerView.NO_POSITION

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
                val resources = itemView.resources
                val maxSize = resources.getDimensionPixelSize(R.dimen.onboarding_artwork_size)
                val availableWidth = itemView.width - itemView.paddingLeft - itemView.paddingRight
                // In a short landscape page the default artwork already
                // overflows the LinearLayout, so the following TextViews can
                // be measured with zero height. Measure their natural height
                // instead; otherwise fitArtwork bailed out and left the
                // artwork huge, clipped, and the name/personality offscreen.
                val widthSpec = View.MeasureSpec.makeMeasureSpec(
                    availableWidth.coerceAtLeast(0),
                    View.MeasureSpec.AT_MOST,
                )
                val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                name.measure(widthSpec, heightSpec)
                personality.measure(widthSpec, heightSpec)
                val textHeight = name.measuredHeight + personality.measuredHeight +
                    resources.getDimensionPixelSize(R.dimen.onboarding_pet_name_margin_top) +
                    resources.getDimensionPixelSize(R.dimen.onboarding_pet_personality_margin_top)
                val size = OnboardingCarouselPolicy.artworkSizePx(
                    availableWidthPx = availableWidth,
                    availableHeightPx = itemView.height - itemView.paddingTop -
                        itemView.paddingBottom - textHeight,
                    maxSizePx = maxSize,
                )
                // If even the text alone fills a short window (large fonts in
                // landscape), keep a small visible pet and let the page scroll
                // vertically to reveal the rest of the copy.
                val fittedSize = size.coerceAtLeast(
                    resources.getDimensionPixelSize(R.dimen.onboarding_artwork_min_size),
                ).coerceAtMost(availableWidth.coerceAtLeast(1))
                val petSide = (fittedSize * .74f).toInt()
                if (box.width == fittedSize && box.height == fittedSize && animation.width == petSide) return
                box.layoutParams = box.layoutParams.apply {
                    width = fittedSize
                    height = fittedSize
                }
                // Place the live rest animation on the illustrated launcher, above its dock.
                for (layer in listOf(artwork, animation)) {
                    // The fallback portrait fills its bounds, unlike the padded animation.
                    val side = if (layer === artwork) (fittedSize * .51f).toInt() else petSide
                    layer.layoutParams = (layer.layoutParams as FrameLayout.LayoutParams).apply {
                        width = side
                        height = side
                        gravity = android.view.Gravity.CENTER_HORIZONTAL or android.view.Gravity.BOTTOM
                        bottomMargin = (fittedSize * (if (layer === artwork) .23f else .17f)).toInt()
                    }
                }
                shadow.layoutParams = (shadow.layoutParams as FrameLayout.LayoutParams).apply {
                    width = (petSide * SHADOW_WIDTH_RATIO).toInt()
                    height = (petSide * SHADOW_HEIGHT_RATIO).toInt()
                    bottomMargin = (fittedSize * .22f).toInt()
                }
            }

            fun bind(pet: PetType, position: Int, isActivePage: Boolean) {
                stopAnimation()
                boundPosition = position
                val petName = itemView.context.getString(pet.displayNameResId)
                val phrase = itemView.context.getString(personalityResId(pet))
                name.text = petName
                personality.text = phrase
                // One TalkBack stop per page: the children are marked
                // not important for accessibility in the layout, and this
                // single description carries name, personality and place.
                // The last page has no next companion to swipe to.
                itemView.contentDescription = itemView.context.getString(
                    if (position == OnboardingCarouselPolicy.pages.lastIndex) {
                        R.string.onboarding_pet_description_last
                    } else {
                        R.string.onboarding_pet_description
                    },
                    petName,
                    phrase,
                    position + 1,
                    OnboardingCarouselPolicy.pages.size,
                )
                itemView.post { fitArtwork() }
                // Official resting animation on the visible page. No static
                // portrait flash while it loads: the page shows only its soft
                // shadow until the rest scene starts. The sprite is revealed
                // solely as a safety fallback if loading fails.
                artwork.visibility = View.INVISIBLE
                animation.onAnimationReady = { artwork.visibility = View.INVISIBLE }
                animation.onRestPreviewUnavailable = { showFallbackArtwork(pet) }
                animation.bind(pet, reducedMotion)
                animation.setActive(isActivePage)
            }

            private fun showFallbackArtwork(pet: PetType) {
                try {
                    artwork.setImageResource(PetStageVisuals.iconRes(pet, onboardingStage(artwork.context, pet)))
                } catch (_: Exception) {
                    artwork.setImageDrawable(null)
                }
                artwork.visibility = View.VISIBLE
            }

            fun stopAnimation() {
                animation.setActive(false)
            }

            /** Pauses/unpauses this page in place when the current page changes. */
            fun updateActive(activePage: Int) {
                if (boundPosition == RecyclerView.NO_POSITION) return
                if (boundPosition == activePage) {
                    animation.setActive(true)
                } else {
                    animation.setActive(false)
                }
            }

            /** Drops the loaded rest bitmaps; the holder is recycled or the dialog is gone. */
            fun releaseAnimation() {
                animation.release()
                artwork.visibility = View.INVISIBLE
            }
        }
    }

    companion object {
        const val TAG: String = "companion_carousel"
        const val RESULT_KEY: String = "onboarding_carousel_result"
        const val RESULT_PET: String = "onboarding_carousel_pet"
        private const val STATE_PAGE: String = "onboarding_carousel_page"
        // Shadow proportions of the designed 260dp artwork (150x26dp).
        private const val SHADOW_WIDTH_RATIO: Float = .41f
        private const val SHADOW_HEIGHT_RATIO: Float = .06f

        fun personalityResId(pet: PetType): Int = when (pet) {
            PetType.BLOOP -> R.string.onboarding_personality_bloop
            PetType.CORGI -> R.string.onboarding_personality_corgi
            PetType.GINGER -> R.string.onboarding_personality_ginger
            PetType.PATITO -> R.string.onboarding_personality_patito
            PetType.MOKI -> R.string.onboarding_personality_moki
            else -> pet.descriptionResId
        }
    }
}
