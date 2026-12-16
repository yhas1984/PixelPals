package com.pixelpals.app.core.economy

/**
 * Honest coin maths shown in Home and the store. Prices and rewards are
 * unchanged; this only explains them.
 *
 * Daily care rewards in PixelPalsRepository.completeDailyTask: feed 14,
 * play 14, clean 12, rest 10, check-in 8 = 58 coins/day from care alone
 * (expeditions and treasures can add more, so the UI says "at least").
 *
 * Product decision (L17): daily tasks are tracked **per companion**, so the
 * guaranteed rate is 58 coins/day for each companion you care for; total daily
 * coins grow with the number of companions (e.g. 7 companions → up to 406 from
 * care alone). The copy says "with each companion" instead of promising a
 * single 58/day total. [nextPetGoal] keeps the conservative one-companion rate
 * (58/day), so the estimated days never under-promise; caring for more
 * companions only makes it faster. Moving the device clock forward while
 * offline cannot be prevented without a server; PixelPalsRepository.todayKey()
 * only guards against setting the clock backwards (a day already rewarded
 * cannot be claimed again).
 */
object EconomyTransparency {
    const val DAILY_CARE_COINS: Int = 14 + 14 + 12 + 10 + 8

    /** Alias explícito (L17): 58 monedas/día por cada compañero cuidado. */
    const val DAILY_CARE_COINS_PER_COMPANION: Int = DAILY_CARE_COINS

    data class NextPetGoal(
        val petName: String,
        val price: Int,
        val missing: Int,
        /** Días estimados con la tasa conservadora de un solo compañero (58/día). */
        val daysAtDailyCareRate: Int,
    )

    /**
     * Cheapest still-locked pet, or null when every pet is owned.
     *
     * [NextPetGoal.daysAtDailyCareRate] assumes a single companion earning
     * [DAILY_CARE_COINS_PER_COMPANION] per day; it is an upper bound on the days
     * needed, not a promise of a 58/day total cap.
     */
    fun nextPetGoal(balance: Int, lockedPets: List<Pair<String, Int>>): NextPetGoal? {
        val (name, price) = lockedPets.filter { it.second > 0 }.minByOrNull { it.second } ?: return null
        val missing = (price - balance).coerceAtLeast(0)
        val days = if (missing == 0) 0 else (missing + DAILY_CARE_COINS_PER_COMPANION - 1) / DAILY_CARE_COINS_PER_COMPANION
        return NextPetGoal(name, price, missing, days)
    }
}
