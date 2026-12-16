package com.pixelpals.app.core.economy

import android.content.Context
import com.pixelpals.app.R

/** One honest line: daily earning rate and distance to the next companion. */
fun economySummaryText(context: Context, balance: Int, lockedPets: List<Pair<String, Int>>): String {
    val goal = EconomyTransparency.nextPetGoal(balance, lockedPets)
        ?: return context.getString(
            R.string.economy_summary_complete,
            EconomyTransparency.DAILY_CARE_COINS,
        )
    return if (goal.missing == 0) {
        context.getString(
            R.string.economy_summary_affordable,
            EconomyTransparency.DAILY_CARE_COINS, goal.petName, goal.price,
        )
    } else {
        val daysText: String = context.resources.getQuantityString(
            R.plurals.economy_days,
            goal.daysAtDailyCareRate,
            goal.daysAtDailyCareRate,
        )
        context.getString(
            R.string.economy_summary,
            EconomyTransparency.DAILY_CARE_COINS, goal.petName, goal.price,
            goal.missing, daysText,
        )
    }
}

/** Short version for Home: daily rate and next goal on a single compact line. */
fun economySummaryCompactText(context: Context, balance: Int, lockedPets: List<Pair<String, Int>>): String {
    val goal = EconomyTransparency.nextPetGoal(balance, lockedPets)
        ?: return context.getString(
            R.string.economy_compact_complete,
            EconomyTransparency.DAILY_CARE_COINS,
        )
    return if (goal.missing == 0) {
        context.getString(
            R.string.economy_compact_affordable,
            EconomyTransparency.DAILY_CARE_COINS, goal.petName, goal.price,
        )
    } else {
        val daysText: String = context.resources.getQuantityString(
            R.plurals.economy_days,
            goal.daysAtDailyCareRate,
            goal.daysAtDailyCareRate,
        )
        context.getString(
            R.string.economy_compact,
            EconomyTransparency.DAILY_CARE_COINS, goal.petName, goal.price,
            goal.missing, daysText,
        )
    }
}
