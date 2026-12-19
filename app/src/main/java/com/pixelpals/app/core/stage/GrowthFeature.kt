package com.pixelpals.app.core.stage

import com.pixelpals.app.BuildConfig

/**
 * Runtime separation between shipped fixes and the Corgi growth/evolution novelty.
 *
 * The novelty (baby pack, growth card, seven-day goal and evolution cutscene) is kept
 * in preview builds while fixes ship normally:
 * - debug builds default to [enabled] = true so the feature can keep being validated;
 * - release builds default to false, so release ships fixes only until every pet has a
 *   baby pack and growth rules. Flip the Gradle default or pass -Ppixelpals.growth=true
 *   when all pets are ready.
 *
 * The value is read dynamically so instrumentation tests can verify the disabled mode;
 * tests must restore it to [BuildConfig.GROWTH_EVOLUTION_ENABLED] afterwards.
 */
object GrowthFeature {
    @Volatile
    var enabled: Boolean = BuildConfig.GROWTH_EVOLUTION_ENABLED
}
