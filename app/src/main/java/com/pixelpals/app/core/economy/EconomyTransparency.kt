package com.pixelpals.app.core.economy

/**
 * Honest coin maths shown in Home and the store. Prices and rewards are
 * unchanged; this only explains them. Daily care rewards in
 * PixelPalsRepository.completeDailyTask: feed 14, play 14, clean 12,
 * rest 10, check-in 8 = 58 coins/day from care alone (expeditions and
 * treasures can add more, so the UI says "at least").
 */
object EconomyTransparency {
    const val DAILY_CARE_COINS: Int = 14 + 14 + 12 + 10 + 8

    data class NextPetGoal(
        val petName: String,
        val price: Int,
        val missing: Int,
        val daysAtDailyCareRate: Int,
    )

    /** Cheapest still-locked pet, or null when every pet is owned. */
    fun nextPetGoal(balance: Int, lockedPets: List<Pair<String, Int>>): NextPetGoal? {
        val (name, price) = lockedPets.filter { it.second > 0 }.minByOrNull { it.second } ?: return null
        val missing = (price - balance).coerceAtLeast(0)
        val days = if (missing == 0) 0 else (missing + DAILY_CARE_COINS - 1) / DAILY_CARE_COINS
        return NextPetGoal(name, price, missing, days)
    }
}
