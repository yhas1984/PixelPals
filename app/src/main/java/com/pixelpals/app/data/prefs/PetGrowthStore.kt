package com.pixelpals.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.GrowthFeature
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetGrowthState
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageSource

/**
 * Per-pet growth state: visible stage, which basic care types have ever been
 * completed, and when the stage started/evolved. Kept in SharedPreferences so
 * PetStageRegistry can resolve synchronously on cold start without a DB cache
 * race; it is included in the progress backup (ProgressBackup.growth).
 *
 * Absent record means ADULT: existing homes are never rewritten by an update.
 * A brand-new home is marked BABY by CompanionRepository once its pack is complete.
 */
class PetGrowthStore(context: Context) : PetStageSource {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun stageOf(pet: PetType): PetStage {
        if (!GrowthFeature.enabled || !GrowthRules.supports(pet)) return PetStage.ADULT
        return PetStage.fromId(prefs.getString(stageKey(pet), null))
    }

    fun careMask(pet: PetType): Int = prefs.getInt(maskKey(pet), 0) and GrowthRules.MAX_CARE_MASK

    fun evolvedAt(pet: PetType): Long = prefs.getLong(evolvedKey(pet), 0L)

    fun childhood(pet: PetType): ChildhoodActivity? =
        ChildhoodActivity.fromName(prefs.getString(childhoodKey(pet), null))

    fun startedAt(pet: PetType): Long = prefs.getLong(startedKey(pet), 0L).coerceAtLeast(0L)

    /**
     * Returns the persisted start of the baby stage. A BABY record without a
     * startedAt (legacy/corrupt backup) starts its week on first read instead of
     * being stuck forever; normal records always have startedAt set by [beginBaby].
     */
    @Synchronized
    fun ensureStartedAt(pet: PetType, now: Long): Long {
        val stored: Long = startedAt(pet)
        if (stored > 0L || !GrowthRules.supports(pet) || stageOf(pet) != PetStage.BABY) return stored
        val started: Long = now.coerceAtLeast(0L)
        prefs.edit().putLong(startedKey(pet), started).apply()
        return started
    }

    fun hasRecord(pet: PetType): Boolean = prefs.contains(stageKey(pet))

    /** Starts a fresh pet as BABY; only called under the complete-pack/fresh-home guard. */
    fun beginBaby(pet: PetType, now: Long = System.currentTimeMillis()): Boolean {
        if (!GrowthFeature.enabled || !GrowthRules.supports(pet)) return false
        prefs.edit()
            .putString(stageKey(pet), PetStage.BABY.id)
            .remove(childhoodKey(pet))
            .putInt(maskKey(pet), 0)
            .putLong(startedKey(pet), now.coerceAtLeast(0L))
            .putLong(evolvedKey(pet), 0L)
            .apply()
        return true
    }

    /**
     * Marks one of the five required basic care types as experienced while BABY.
     * Idempotent; returns true only when a new bit was added.
     */
    @Synchronized
    fun recordBasicCare(pet: PetType, action: CareSceneAction): Boolean {
        val bit: Int = GrowthRules.bitFor(action)
        if (!GrowthFeature.enabled || bit == 0 || !GrowthRules.supports(pet) || stageOf(pet) != PetStage.BABY) return false
        val current: Int = careMask(pet)
        if (current and bit != 0) return false
        prefs.edit().putInt(maskKey(pet), current or bit).apply()
        return true
    }

    /** BABY -> ADULT; idempotent. Returns true only when the stage actually changed. */
    @Synchronized
    fun completeEvolution(pet: PetType, now: Long = System.currentTimeMillis(),
                          memory: ChildhoodActivity? = null): Boolean {
        if (!GrowthFeature.enabled || !GrowthRules.supports(pet) || stageOf(pet) != PetStage.BABY) return false
        // One-time transition. The caller waits on IO before showing the adult or reloading the service.
        val persisted: Boolean = prefs.edit()
            .putString(stageKey(pet), PetStage.ADULT.id)
            .putString(childhoodKey(pet), memory?.name)
            .putLong(evolvedKey(pet), now.coerceAtLeast(0L))
            .commit()
        check(persisted) { "Could not persist evolution" }
        return true
    }

    /**
     * Solo para builds de depuración: fuerza la etapa visible en ambos sentidos
     * sin exigir tiempo, vínculo ni cuidados. Conserva el careMask y ajusta los
     * timestamps para que la tarjeta de crecimiento y las copias sigan coherentes.
     */
    @Synchronized
    fun debugSetStage(pet: PetType, stage: PetStage, now: Long = System.currentTimeMillis()): Boolean {
        if (!GrowthFeature.enabled || !GrowthRules.supports(pet)) return false
        val started: Long = startedAt(pet).takeIf { it > 0L } ?: now.coerceAtLeast(0L)
        val editor: SharedPreferences.Editor = prefs.edit()
            .putString(stageKey(pet), stage.id)
            .putLong(startedKey(pet), started)
        if (stage == PetStage.ADULT) {
            editor.putLong(evolvedKey(pet), now.coerceAtLeast(0L))
        } else {
            editor.putLong(evolvedKey(pet), 0L)
        }
        editor.apply()
        return true
    }

    /** Snapshot for the progress backup; only pets with a growth record are included. */
    fun snapshot(): List<PetGrowthState> = PetType.entries.mapNotNull { pet ->
        if (!hasRecord(pet)) return@mapNotNull null
        PetGrowthState(
            petId = pet.name.lowercase(),
            stage = PetStage.fromId(prefs.getString(stageKey(pet), null)),
            careMask = careMask(pet),
            startedAt = prefs.getLong(startedKey(pet), 0L).coerceAtLeast(0L),
            evolvedAt = evolvedAt(pet).coerceAtLeast(0L),
            childhood = childhood(pet),
        )
    }

    /** Replaces all growth records; null (old backup) clears to the ADULT default. */
    @Synchronized
    fun restore(states: List<PetGrowthState>?) {
        val editor: SharedPreferences.Editor = prefs.edit().clear()
        states.orEmpty().forEach { state ->
            val pet: PetType = PetType.entries.firstOrNull { it.name.equals(state.petId, ignoreCase = true) } ?: return@forEach
            editor.putString(stageKey(pet), state.stage.id)
                .putInt(maskKey(pet), state.careMask and GrowthRules.MAX_CARE_MASK)
                .putLong(startedKey(pet), state.startedAt.coerceAtLeast(0L))
                .putLong(evolvedKey(pet), state.evolvedAt.coerceAtLeast(0L))
                .putString(childhoodKey(pet), state.childhood?.name)
        }
        editor.apply()
    }

    /** Test/debug helper; not used by production flows. */
    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun stageKey(pet: PetType): String = "stage_" + pet.name.lowercase()
    private fun childhoodKey(pet: PetType): String = "childhood_" + pet.name.lowercase()
    private fun maskKey(pet: PetType): String = "care_mask_" + pet.name.lowercase()
    private fun startedKey(pet: PetType): String = "started_at_" + pet.name.lowercase()
    private fun evolvedKey(pet: PetType): String = "evolved_at_" + pet.name.lowercase()

    companion object {
        const val PREFS_NAME: String = "pixelpals_growth"
    }
}
