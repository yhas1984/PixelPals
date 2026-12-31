package com.pixelpals.app.data.catalog

import com.pixelpals.app.core.domain.PetType
import android.graphics.ColorMatrix
import org.json.JSONObject

/**
 * Cosmético que NO se pega al cuerpo del pet (no requiere alineación).
 *
 * - [TintEffect]: recolorea el sprite completo — sigue todos los movimientos
 *   porque es el mismo sprite con un filtro de color.
 * - [AuraEffect]: partículas que orbitan alrededor del pet (siguen la posición
 *   de la ventana, no el contorno del cuerpo).
 * - [FloatEffect]: objeto que flota adyacente al pet con física propia.
 */
sealed class CosmeticEffect {

    enum class Trigger { STROKE, TAP, RELEASE }

    enum class Touch(val id: String, val trigger: Trigger, val durationMs: Int) {
        BLOOM("touch_bloom", Trigger.STROKE, 700),
        RIPPLE("touch_ripple", Trigger.TAP, 550),
    }

    enum class Trail(val id: String, val durationMs: Int) {
        HONEY("trail_honey", 550),
        COMET("trail_comet", 450),
    }

    data class TouchEffect(val style: Touch) : CosmeticEffect()
    data class TrailEffect(val style: Trail) : CosmeticEffect()

    data class TintEffect(
        /** Escala RGB aplicada al sprite (1f = sin cambio). */
        val redScale: Float = 1f,
        val greenScale: Float = 1f,
        val blueScale: Float = 1f,
        /** Saturación: 1f = normal, 0f = gris. */
        val saturation: Float = 1f,
    ) : CosmeticEffect() {
        fun toColorMatrix(pet: PetType? = null): ColorMatrix {
            val m = ColorMatrix()
            m.setSaturation(saturation)
            val scale = ColorMatrix()
            // Preserve the shaded red midtones of Diablillo under cool tints.
            val red = if (pet == PetType.DIABLILLO && blueScale > 1f && redScale < .8f)
                .8f + .2f * redScale else redScale
            scale.setScale(red, greenScale, blueScale, 1f)
            m.postConcat(scale)
            return m
        }
    }

    data class AuraEffect(
        val emoji: String,
        /** Número de partículas orbitando. */
        val count: Int = 6,
        /** Radio de la órbita en fracción del petSpriteSize. */
        val radiusRatio: Float = 0.85f,
        /** Velocidad angular (rad/s). */
        val speed: Float = 1.6f,
        /** Tamaño del emoji en fracción del petSpriteSize. */
        val sizeRatio: Float = 0.18f,
        val artwork: String = "",
    ) : CosmeticEffect()

    data class FloatEffect(
        val emoji: String,
        /** Offset horizontal en fracción del petSpriteSize (0 = centrado). */
        val xRatio: Float = 0.75f,
        /** Offset vertical en fracción del petSpriteSize (negativo = arriba). */
        val yRatio: Float = -0.55f,
        /** Amplitud del bobbing vertical en fracción del petSpriteSize. */
        val bobAmplitude: Float = 0.08f,
        /** Velocidad del bobbing (rad/s). */
        val bobSpeed: Float = 2.2f,
        /** Tamaño del emoji en fracción del petSpriteSize. */
        val sizeRatio: Float = 0.30f,
        val artwork: String = "",
    ) : CosmeticEffect()

    companion object {
        fun fromJson(json: JSONObject, artwork: String = ""): CosmeticEffect? {
            return when (json.optString("type")) {
                "touch" -> Touch.entries.find { it.id == artwork }?.let(::TouchEffect)
                "trail" -> Trail.entries.find { it.id == artwork }?.let(::TrailEffect)
                "tint" -> TintEffect(
                    redScale = json.optDouble("redScale", 1.0).toFloat(),
                    greenScale = json.optDouble("greenScale", 1.0).toFloat(),
                    blueScale = json.optDouble("blueScale", 1.0).toFloat(),
                    saturation = json.optDouble("saturation", 1.0).toFloat(),
                )
                "aura" -> AuraEffect(
                    artwork = artwork,
                    emoji = json.optString("emoji", "✨"),
                    count = json.optInt("count", 6),
                    radiusRatio = json.optDouble("radiusRatio", 0.85).toFloat(),
                    speed = json.optDouble("speed", 1.6).toFloat(),
                    sizeRatio = json.optDouble("sizeRatio", 0.18).toFloat(),
                )
                "float" -> FloatEffect(
                    artwork = artwork,
                    emoji = json.optString("emoji", "👑"),
                    xRatio = json.optDouble("xRatio", 0.75).toFloat(),
                    yRatio = json.optDouble("yRatio", -0.55).toFloat(),
                    bobAmplitude = json.optDouble("bobAmplitude", 0.08).toFloat(),
                    bobSpeed = json.optDouble("bobSpeed", 2.2).toFloat(),
                    sizeRatio = json.optDouble("sizeRatio", 0.30).toFloat(),
                )
                else -> null
            }
        }
    }
}

/**
 * Cosmético equipable: nombre, precio y efecto.
 * Cargado desde assets/cosmetics_catalog.json.
 */
data class Cosmetic(
    val id: String,
    val displayName: String,
    val description: String,
    val productId: String,
    val effect: CosmeticEffect,
    val coinPrice: Int? = null,
) {
    val pilot: Boolean get() = effect is CosmeticEffect.TouchEffect || effect is CosmeticEffect.TrailEffect ||
        id.startsWith("touch_") || id.startsWith("trail_") || PilotAura.find(id) != null

    /** Floating props stay resolvable for previous owners, including restored purchases. */
    val retired: Boolean get() = effect is CosmeticEffect.FloatEffect
}
