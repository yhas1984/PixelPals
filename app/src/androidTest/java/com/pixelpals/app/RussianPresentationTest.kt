package com.pixelpals.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.feature.home.CompanionGreetings
import com.pixelpals.app.feature.home.SharedMoment
import com.pixelpals.app.feature.store.coinQuantity
import com.pixelpals.app.feature.store.coinRewardLabel
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RussianPresentationTest {
    private fun localized(tag: String): Context {
        val base: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val config: Configuration = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    @Test
    fun coinBalancesAndPurchaseConfirmationsUseTheRealNumber(): Unit {
        val ru: Context = localized("ru-RU")
        val endings: Map<Int, String> = mapOf(
            0 to "монет", 1 to "монета", 2 to "монеты", 5 to "монет",
            11 to "монет", 12 to "монет", 21 to "монета", 24 to "монеты", 101 to "монета",
        )
        for ((amount, noun) in endings) {
            val label: String = "$amount $noun"
            assertEquals(label, ru.coinQuantity(amount))
            assertEquals("Баланс · $label", ru.resources.getQuantityString(R.plurals.explorer_balance, amount, amount))
            val confirm: String = ru.resources.getQuantityString(R.plurals.explorer_confirm, amount, 250, amount, "Кокетка")
            assertTrue(confirm, confirm.contains("Останется $label."))
        }
    }

    @Test
    fun videoRewardsUseThePluralOfTheAmountShown(): Unit {
        val ru: Context = localized("ru-RU")
        val rewards: List<Int> = listOf(0, 6, 12, 18, 24, 30)
        assertEquals(
            listOf("+0 монет", "+6 монет", "+12 монет", "+18 монет", "+24 монеты", "+30 монет"),
            rewards.map { ru.coinRewardLabel(it) },
        )
        assertEquals("+21 монета", ru.coinRewardLabel(21))
        assertEquals("+11 монет", ru.coinRewardLabel(11))
        assertEquals("+6 monedas", localized("es").coinRewardLabel(6))
        assertEquals("+30 coins", localized("en").coinRewardLabel(30))
    }

    @Test
    fun remainingCoinsAfterVideoUseTheAccusative(): Unit {
        val ru: Context = localized("ru-RU")
        val endings: Map<Int, String> = mapOf(
            1 to "монету", 2 to "монеты", 5 to "монет", 11 to "монет",
            14 to "монет", 21 to "монету", 24 to "монеты", 111 to "монет",
        )
        for ((amount, noun) in endings) {
            val label: String = ru.resources.getQuantityString(R.plurals.video_remaining, amount, amount)
            assertTrue(label, label.endsWith("$amount $noun."))
        }
        assertEquals("Aún te faltará 1 moneda.", localized("es").resources.getQuantityString(R.plurals.video_remaining, 1, 1))
        assertEquals("You’ll still need 2 coins.", localized("en").resources.getQuantityString(R.plurals.video_remaining, 2, 2))
    }

    @Test
    fun stageLabelsMatchTheCompanionInBothAges(): Unit {
        val ru: Context = localized("ru-RU")
        for (pet in PetType.entries) {
            val feminine: Boolean = pet in setOf(PetType.GINGER, PetType.MENTA, PetType.TELA)
            assertEquals(if (feminine) "Малышка" else "Малыш",
                ru.getString(PetStageVisuals.stageLabel(pet, PetStage.BABY)))
            assertEquals(if (feminine) "Взрослая" else "Взрослый",
                ru.getString(PetStageVisuals.stageLabel(pet, PetStage.ADULT)))
        }
    }

    @Test
    fun memoriesPreserveNicknamesAndDeclineDays(): Unit {
        val ru: Context = localized("ru")
        for ((days, ago) in mapOf(1 to "вчера", 2 to "2 дня назад", 5 to "5 дней назад", 21 to "21 день назад")) {
            for (pet in PetType.entries) {
                val text: String = CompanionGreetings.remembered(
                    ru, pet, "Рыжик", "Саша", SharedMoment(BondMoment.PLAY, days),
                )
                assertTrue(text, text.contains("Саша") && text.contains("Рыжик") && text.contains(ago))
            }
        }
    }

    @Test
    fun localizedCatalogKeepsPricesAndProductIdentityAcrossLanguageChanges(): Unit {
        val english = CosmeticCatalog.all(localized("en"))
        val ru: Context = localized("ru-RU")
        val russian = CosmeticCatalog.all(ru)
        assertTrue(english.isNotEmpty())
        assertEquals(english.map { it.id }, russian.map { it.id })
        val cyrillic = Regex("[А-Яа-яЁё]")
        for ((original, translated) in english.zip(russian)) {
            assertEquals(original.productId, translated.productId)
            assertEquals(original.coinPrice, translated.coinPrice)
            assertEquals(original.effect.javaClass, translated.effect.javaClass)
            assertTrue(translated.id, cyrillic.containsMatchIn(translated.displayName))
            assertTrue(translated.id, cyrillic.containsMatchIn(translated.description))
        }
        assertEquals(english, CosmeticCatalog.all(localized("en")))
        for (look in PetLook.entries) {
            assertTrue(look.name, cyrillic.containsMatchIn(ru.getString(look.title)))
        }
    }
}
