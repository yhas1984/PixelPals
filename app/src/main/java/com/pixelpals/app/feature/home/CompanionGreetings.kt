package com.pixelpals.app.feature.home

import android.content.Context
import androidx.annotation.StringRes
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.runtime.PetBondStage

/** Builds local, personalised greetings shown in the companion home. */
object CompanionGreetings {
    @StringRes
    internal fun thanks(pet: PetType): Int? = when (pet) {
        PetType.CORGI -> R.string.response_corgi
        PetType.GINGER -> R.string.response_ginger
        PetType.LUMI -> R.string.response_lumi
        else -> null
    }

    internal fun habitual(context: Context, pet: PetType, petName: String, userName: String, habit: SharedHabit): String {
        val resource: Int = when (habit.action) {
            CareSceneAction.REST -> R.string.habit_rest_greeting
            CareSceneAction.FEED -> R.string.memory_ritual_food
            CareSceneAction.PET -> R.string.memory_ritual_pet
            else -> when (pet) {
                PetType.CORGI -> R.string.memory_ritual_ball
                PetType.GINGER -> R.string.memory_ritual_yarn
                PetType.LUMI -> R.string.memory_ritual_star
                else -> R.string.memory_ritual_play
            }
        }
        val text: String = context.getString(resource, petName)
        return if (userName.isBlank()) text else context.getString(R.string.bond_named_greeting, userName.trim(), text)
    }

    internal fun remembered(context: Context, pet: PetType, petName: String, userName: String, memory: SharedMoment): String {
        val ritual = memory.isRitual
        val resource = when (memory.action) {
            BondMoment.FEED -> if (ritual) R.string.memory_ritual_food else R.string.memory_recent_food
            BondMoment.PLAY -> when (pet) {
                PetType.CORGI -> if (ritual) R.string.memory_ritual_ball else R.string.memory_recent_ball
                PetType.GINGER -> if (ritual) R.string.memory_ritual_yarn else R.string.memory_recent_yarn
                PetType.LUMI -> if (ritual) R.string.memory_ritual_star else R.string.memory_recent_star
                else -> if (ritual) R.string.memory_ritual_play else R.string.memory_recent_play
            }
            else -> if (ritual) R.string.memory_ritual_pet else R.string.memory_recent_pet
        }
        val whenPlayed = if (memory.daysAgo == 1) context.getString(R.string.memory_yesterday)
            else context.resources.getQuantityString(R.plurals.memory_days_ago, memory.daysAgo, memory.daysAgo)
        val text = if (ritual) context.getString(resource, petName) else context.getString(resource, petName, whenPlayed)
        return if (userName.isBlank()) text else context.getString(R.string.bond_named_greeting, userName.trim(), text)
    }

    fun home(context: Context, petName: String, userName: String, bond: Int,
             pet: PetType? = null, habit: BondMoment? = null): String {
        val cleanUserName: String = userName.trim()
        val cleanPetName: String = petName.trim()
        val learned = when (habit) {
            BondMoment.PET -> when (pet) {
                PetType.CORGI -> R.string.bond_corgi_pet
                PetType.GINGER -> R.string.bond_ginger_pet
                PetType.LUMI -> R.string.bond_lumi_pet
                else -> null
            }
            BondMoment.PLAY -> when (pet) {
                PetType.CORGI -> R.string.bond_corgi_play
                PetType.GINGER -> R.string.bond_ginger_play
                PetType.LUMI -> R.string.bond_lumi_play
                else -> null
            }
            BondMoment.FEED -> when (pet) {
                PetType.CORGI -> R.string.bond_corgi_feed
                PetType.GINGER -> R.string.bond_ginger_feed
                PetType.LUMI -> R.string.bond_lumi_feed
                else -> null
            }
            else -> null
        }
        if (learned != null) {
            val greeting = context.getString(learned, cleanPetName)
            return if (cleanUserName.isEmpty()) greeting
            else context.getString(R.string.bond_named_greeting, cleanUserName, greeting)
        }
        val resource: Int = homeGreetingResource(bond, cleanUserName.isNotEmpty())
        return if (cleanUserName.isEmpty()) {
            context.getString(resource, cleanPetName)
        } else {
            context.getString(resource, cleanUserName, cleanPetName)
        }
    }

    @StringRes
    internal fun bubble(pet: PetType, moment: BondMoment, bond: Int): Int? {
        val close = PetBondStage.fromBond(bond) >= PetBondStage.TRUSTED
        return when (moment) {
            BondMoment.PET -> when (pet) {
                PetType.CORGI -> if (close) R.string.bond_corgi_close else R.string.bond_corgi_touch
                PetType.GINGER -> if (close) R.string.bond_ginger_close else R.string.bond_ginger_touch
                PetType.LUMI -> if (close) R.string.bond_lumi_close else R.string.bond_lumi_touch
                else -> null
            }
            BondMoment.PLAY -> when (pet) {
                PetType.CORGI -> R.string.bond_corgi_invite
                PetType.GINGER -> R.string.bond_ginger_invite
                PetType.LUMI -> R.string.bond_lumi_invite
                else -> null
            }
            BondMoment.FEED -> R.string.bond_meal
            else -> null
        }
    }
}

@StringRes
internal fun homeGreetingResource(bond: Int, hasUserName: Boolean): Int {
    if (!hasUserName) {
        return when {
            bond >= 50 -> R.string.home_greeting_close
            bond >= 15 -> R.string.home_greeting_friend
            else -> R.string.home_greeting_new
        }
    }
    return when {
        bond >= 50 -> R.string.home_greeting_named_close
        bond >= 15 -> R.string.home_greeting_named_friend
        else -> R.string.home_greeting_named_new
    }
}
