package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CompanionPalette
import com.pixelpals.app.core.visuals.PetStageVisuals

/** The same portrait and stage vocabulary in the room and the catalogue. */
internal class CompanionStyle(context: Context, private val pet: PetType, private val stage: PetStage) {
    private val accent: Int = CompanionPalette.forPet(pet, stage).accent
    private val surface: Int = ContextCompat.getColor(context, R.color.surface_elevated)
    private val base: Int = ContextCompat.getColor(context, R.color.surface_base)
    private val ink: Int = ContextCompat.getColor(context, R.color.text_primary)
    private val stroke: Int = ContextCompat.getColor(context, R.color.stroke_soft)
    private val line: Int = HomeUi.dp(context, 1).coerceAtLeast(1)
    val stageLabel: Int = if (stage == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult

    fun bindPortrait(view: ImageView, artwork: android.graphics.Bitmap? = null) {
        val portrait = artwork ?: if (stage == PetStage.ADULT) Other3dArtwork.portrait(view.context, pet) else null
        if (portrait != null) view.setImageBitmap(portrait)
        else view.setImageResource(PetStageVisuals.iconRes(pet, stage))
        val backdrop: Int = when (pet) {
            PetType.ANGEL -> 0xff7780bb.toInt()
            PetType.BLOOP, PetType.YUKI -> 0xff6086bd.toInt()
            else -> accent
        }
        view.background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(blend(surface, backdrop, .22f), blend(surface, backdrop, .53f))).apply {
            shape = GradientDrawable.OVAL
            setStroke(line, blend(stroke, backdrop, .6f))
        }
    }

    fun bindStage(view: TextView) {
        view.setText(stageLabel)
        view.setTextColor(ink)
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        view.gravity = Gravity.CENTER
        view.background = HomeUi.surface(blend(surface, accent, .13f), 12f * line).apply {
            setStroke(line, blend(stroke, accent, .48f))
        }
        view.setPadding(line * 9, line * 3, line * 9, line * 3)
    }

    fun card(radius: Float, selected: Boolean = false): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(blend(surface, accent, if (selected) .20f else .08f), surface)).apply {
            cornerRadius = radius
            if (selected) setStroke(2 * line, blend(ink, accent, .48f))
            else setStroke(line, blend(stroke, accent, .26f))
        }

    fun page(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(blend(base, accent, .13f), base, base, base))

    private fun blend(first: Int, second: Int, weight: Float): Int = ColorUtils.blendARGB(first, second, weight)
}

internal class HomeIdentity(context: Context) : LinearLayout(context) {
    private val portrait: ImageView = object : ImageView(context) {
        private val paint: Paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val source: Rect = Rect()
        private val destination: Rect = Rect()
        override fun onDraw(canvas: Canvas): Unit {
            val sheet: Bitmap = illusionSheet ?: return super.onDraw(canvas)
            val side: Int = sheet.width / 4
            source.set(0, 0, side, side)
            destination.set(paddingLeft, paddingTop, width - paddingRight, height - paddingBottom)
            canvas.drawBitmap(sheet, source, destination, paint)
        }
    }
    // Borrow frame zero only while the scene owns the atlas.
    var illusionSheet: Bitmap? = null
        set(value) {
            field = value
            portrait.invalidate()
        }
    private val stageLabel: TextView = TextView(context).apply { textSize = 11f }
    val title: TextView = HomeUi.text(context, context.getString(R.string.home_title), 26f)
    val description: TextView = HomeUi.text(context, context.getString(R.string.home_loading), 14f)

    init {
        gravity = Gravity.CENTER_VERTICAL
        val unit: Int = HomeUi.dp(context, 1).coerceAtLeast(1)
        val side: Int = HomeUi.dp(context, 76)
        val imagePadding: Int = HomeUi.dp(context, 7)
        portrait.setPadding(imagePadding, imagePadding, imagePadding, imagePadding)
        portrait.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(portrait, LayoutParams(side, side).apply { marginEnd = HomeUi.dp(context, 14) })
        title.setPadding(0, 0, 0, 0)
        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true)
        description.setPadding(0, unit * 2, 0, 0)
        val details = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(stageLabel, LayoutParams(-2, -2).apply { bottomMargin = unit * 2 })
            addView(title, LayoutParams(-1, -2))
            addView(description, LayoutParams(-1, -2))
        }
        addView(details, LayoutParams(0, -2, 1f))
        setPadding(0, unit * 8, 0, unit * 4)
    }

    fun bind(style: CompanionStyle) {
        illusionSheet = null
        style.bindPortrait(portrait)
        style.bindStage(stageLabel)
    }
}
