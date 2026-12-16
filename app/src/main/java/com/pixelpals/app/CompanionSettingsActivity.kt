package com.pixelpals.app

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentContainerView
import com.pixelpals.app.core.ui.applySystemBarAppearance
import com.pixelpals.app.core.ui.SecureWindow
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.RootNavigator
import com.pixelpals.app.navigation.StoreSection

/** Single settings screen: compact top bar + one scrolling [SettingsFragment]. */
class CompanionSettingsActivity : AppCompatActivity(), RootNavigator {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = ContextCompat.getColor(this, R.color.surface_base)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.surface_base)
        applySystemBarAppearance(this)
        SecureWindow.hideOverlayWindows(window)

        val topBarHeight: Int = resources.getDimensionPixelSize(R.dimen.top_bar_height)
        val touchTarget: Int = resources.getDimensionPixelSize(R.dimen.touch_min)
        val spaceXs: Int = resources.getDimensionPixelSize(R.dimen.space_xs)
        val spaceL: Int = resources.getDimensionPixelSize(R.dimen.space_l)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(this@CompanionSettingsActivity, R.color.surface_base))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = topBarHeight
            setPadding(spaceXs, 0, spaceL, 0)
        }
        val back = ImageButton(this).apply {
            id = R.id.settingsBack
            setImageResource(R.drawable.ic_arrow_back)
            imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this@CompanionSettingsActivity, R.color.text_primary),
            )
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = getString(R.string.settings_back)
            setOnClickListener { finish() }
            layoutParams = LinearLayout.LayoutParams(touchTarget, touchTarget)
        }
        val title = TextView(this).apply {
            text = getString(R.string.home_settings)
            textSize = 20f
            setTextColor(ContextCompat.getColor(this@CompanionSettingsActivity, R.color.text_primary))
            typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        bar.addView(back)
        bar.addView(title)
        root.addView(bar)
        root.addView(
            FragmentContainerView(this).apply { id = R.id.companionSettings },
            LinearLayout.LayoutParams(-1, 0, 1f),
        )
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), androidx.core.graphics.Insets.NONE)
                .build()
        }
        ViewCompat.requestApplyInsets(root)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.companionSettings, SettingsFragment())
                .commit()
        }
    }

    override fun navigate(destination: PixelPalsDestination, storeSection: StoreSection?): Unit {
        startActivity(MainActivity.createIntent(this, destination, storeSection))
        finish()
    }
}
