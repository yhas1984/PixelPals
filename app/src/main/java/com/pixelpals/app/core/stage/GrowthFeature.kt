package com.pixelpals.app.core.stage

import com.pixelpals.app.BuildConfig

/**
 * Runtime kill-switch for the growth/evolution feature.
 *
 * All 12 pets now have complete baby packs and the flow ships enabled by default in
 * debug and release. Pass -Ppixelpals.growth=false to build the disabled mode for
 * regression checks.
 *
 * The value is read dynamically so instrumentation tests can verify the disabled mode;
 * tests must restore it to [BuildConfig.GROWTH_EVOLUTION_ENABLED] afterwards.
 */
object GrowthFeature {
    @Volatile
    var enabled: Boolean = BuildConfig.GROWTH_EVOLUTION_ENABLED
}
