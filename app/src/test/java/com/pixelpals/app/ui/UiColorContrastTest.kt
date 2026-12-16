package com.pixelpals.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * WCAG AA contrast guard for the semantic color tokens used by the warm UI.
 * Catches night-mode regressions (e.g. white text on the lighter night brand
 * green or light text on the fixed golden buttons) before they reach a build.
 */
class UiColorContrastTest {
    @Test
    fun textTokensMeetWcagAaInLightAndNight() {
        val light = colors("values/colors.xml")
        val night = light + colors("values-night/colors.xml")
        val pairs = listOf(
            "text_primary" to "surface_base",
            "text_secondary" to "surface_base",
            "text_secondary" to "surface_elevated",
            "on_brand" to "brand_primary",
            "on_golden" to "golden_accent",
            "price_text" to "surface_base",
            "price_text" to "surface_elevated",
            "coral_text" to "surface_base",
            "text_on_accent" to "coral_accent",
            "status_success_fg" to "surface_base",
            "status_error_fg" to "surface_base",
        )
        for ((theme, palette) in listOf("light" to light, "night" to night)) {
            for ((foreground, background) in pairs) {
                val fg = requireColor(palette, foreground)
                val bg = requireColor(palette, background)
                val ratio = contrast(fg, bg)
                assertTrue(
                    "$theme: $foreground ($fg) on $background ($bg) is ${"%.2f".format(ratio)}:1, below WCAG AA 4.5:1",
                    ratio >= 4.5,
                )
            }
        }
    }

    private fun colors(relativePath: String): Map<String, String> {
        val candidates = listOf(
            File("src/main/res/$relativePath"),
            File("app/src/main/res/$relativePath"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Color resource not found: $relativePath (cwd=${File(".").absolutePath})")
        return Regex("<color name=\"([^\"]+)\">(#[0-9A-Fa-f]{6})</color>")
            .findAll(file.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun requireColor(palette: Map<String, String>, name: String): String =
        palette[name] ?: error("Missing color token: $name")

    private fun contrast(first: String, second: String): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    private fun luminance(hex: String): Double {
        val value = hex.removePrefix("#")
        fun channel(offset: Int): Double {
            val sRGB = value.substring(offset, offset + 2).toInt(16) / 255.0
            return if (sRGB <= 0.03928) sRGB / 12.92 else ((sRGB + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(0) + 0.7152 * channel(2) + 0.0722 * channel(4)
    }
}
