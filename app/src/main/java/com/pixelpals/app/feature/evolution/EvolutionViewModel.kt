package com.pixelpals.app.feature.evolution

import com.pixelpals.app.core.review.PendingReviewMomentStore
import com.pixelpals.app.core.review.ReviewMoment
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixelpals.app.PetService
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.EvolutionResult
import com.pixelpals.app.core.stage.GrowthRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One-shot state machine for the evolution cutscene; survives configuration changes. */
internal sealed interface EvolutionState {
    data object Loading : EvolutionState
    data class Playing(val displayName: String) : EvolutionState
    data class Saving(val displayName: String) : EvolutionState
    data class Final(val displayName: String) : EvolutionState
    data class SaveError(val displayName: String, val message: String) : EvolutionState
    data class LoadError(val message: String) : EvolutionState
    data object AlreadyAdult : EvolutionState
    data object NotReady : EvolutionState
}

/**
 * Validates readiness, plays nothing itself and owns the single idempotent commit.
 *
 * The Activity drives the visual timeline and calls [onPlaybackFinished] at its natural end
 * or when the user skips. [retry] re-runs either the load/validation or the commit.
 */
class EvolutionViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application get() = getApplication()
    private val repository = AppServices.repository(application)
    private val mutableState: MutableStateFlow<EvolutionState> = MutableStateFlow(EvolutionState.Loading)
    internal val state: StateFlow<EvolutionState> = mutableState.asStateFlow()

    /** Decoded sprites; set on the main thread before [EvolutionState.Playing] is published. */
    internal var sprites: EvolutionSprites? = null
        private set

    private var pet: PetType? = null
    private var initialized: Boolean = false

    /** Starts validation/loading once per ViewModel (safe to call again after recreation). */
    internal fun start(pet: PetType) {
        if (initialized) return
        initialized = true
        this.pet = pet
        loadAndPrepare()
    }

    /** Called once when the cutscene reaches its natural end or is skipped. */
    internal fun onPlaybackFinished() {
        val current: EvolutionState.Playing = state.value as? EvolutionState.Playing ?: return
        mutableState.value = EvolutionState.Saving(current.displayName)
        launchCommit(current.displayName)
    }

    /** Retries whichever step failed: loading/validation or saving. */
    internal fun retry() {
        when (val current = state.value) {
            is EvolutionState.LoadError -> loadAndPrepare()
            is EvolutionState.SaveError -> {
                mutableState.value = EvolutionState.Saving(current.displayName)
                launchCommit(current.displayName)
            }
            else -> Unit
        }
    }

    private fun loadAndPrepare() {
        val currentPet: PetType = pet ?: return
        mutableState.value = EvolutionState.Loading
        viewModelScope.launch {
            try {
                if (!GrowthRules.supports(currentPet)) {
                    mutableState.value = EvolutionState.NotReady
                    return@launch
                }
                val progress = repository.getGrowthProgress(currentPet)
                when {
                    !progress.supported -> mutableState.value = EvolutionState.NotReady
                    progress.isAdult -> mutableState.value = EvolutionState.AlreadyAdult
                    !progress.canEvolve -> mutableState.value = EvolutionState.NotReady
                    else -> {
                        val displayName: String = resolveDisplayName(currentPet)
                        val loaded: EvolutionSprites = EvolutionSpritesLoader.load(app, currentPet)
                        sprites = loaded
                        mutableState.value = EvolutionState.Playing(displayName)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = EvolutionState.LoadError(app.getString(R.string.evolution_error_load))
            }
        }
    }

    private suspend fun resolveDisplayName(pet: PetType): String {
        val fallback: String = app.getString(pet.displayNameResId)
        val nickname: String = try {
            AppServices.companions(app).dao.getHome(pet.name.lowercase())?.nickname?.trim().orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ""
        }
        return nickname.ifEmpty { fallback }
    }

    private fun launchCommit(displayName: String) {
        val currentPet: PetType = pet ?: run {
            mutableState.value = EvolutionState.SaveError(displayName, app.getString(R.string.evolution_error_save))
            return
        }
        viewModelScope.launch {
            val result: EvolutionResult? = try {
                repository.evolvePet(currentPet)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            when (result) {
                is EvolutionResult.Evolved, is EvolutionResult.AlreadyAdult -> {
                    if (result is EvolutionResult.Evolved) {
                        PendingReviewMomentStore(app).record(ReviewMoment.EVOLUTION, currentPet.name.lowercase())
                    }
                    // The Activity is foreground here, so the overlay is already hidden and is
                    // recreated with ADULT art before the app can return to background.
                    runCatching { PetService.requestOverlayReload(app) }
                    mutableState.value = EvolutionState.Final(displayName)
                }
                is EvolutionResult.NotReady -> {
                    mutableState.value = EvolutionState.SaveError(
                        displayName,
                        app.getString(R.string.evolution_error_not_ready),
                    )
                }
                EvolutionResult.Unsupported -> {
                    mutableState.value = EvolutionState.SaveError(
                        displayName,
                        app.getString(R.string.evolution_error_unsupported),
                    )
                }
                null -> {
                    mutableState.value = EvolutionState.SaveError(
                        displayName,
                        app.getString(R.string.evolution_error_save),
                    )
                }
            }
        }
    }

}
