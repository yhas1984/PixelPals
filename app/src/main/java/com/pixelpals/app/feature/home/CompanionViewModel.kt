package com.pixelpals.app.feature.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixelpals.app.PetService
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.*
import com.pixelpals.app.status.MemoryMoment
import com.pixelpals.app.status.PetStatusSnapshot
import com.pixelpals.app.core.review.ReviewMoment
import com.pixelpals.app.core.review.ReviewPromptInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CompanionWorld(
    val home: CompanionHomeEntity? = null,
    val placements: List<HomeDecorationEntity> = emptyList(),
    val inventory: List<DecorationInventoryEntity> = emptyList(),
    val expedition: CompanionExpeditionEntity? = null,
    val sharedMoments: List<CompanionJournalEntity> = emptyList(),
)

/**
 * Eventos pendientes de las vueltas de expedición: botín y momento de review.
 *
 * Sustituye a los `SharedFlow` sin replay: el estado vive en el ViewModel, así
 * que si la pestaña se pausa, se cambia de pestaña o la actividad se recrea
 * antes de que haya un colector, el botín y el review no se pierden. [publish]
 * publica ambos en una sola instantánea (la recompensa siempre va antes que el
 * review) y cada consumidor los retira una sola vez con [consumeReward] o
 * [consumeReviewMoment].
 */
class PendingCompanionEvents {
    data class State(
        val rewards: List<ExpeditionReward> = emptyList(),
        val reviewMoments: List<ReviewPromptInput> = emptyList(),
    )

    private val mutableState: MutableStateFlow<State> = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    /** Encola [reward] y, si existe, su [reviewMoment] en una única actualización. */
    @Synchronized
    fun publish(reward: ExpeditionReward, reviewMoment: ReviewPromptInput? = null): Unit {
        val current: State = mutableState.value
        mutableState.value = current.copy(
            rewards = current.rewards + reward,
            reviewMoments = if (reviewMoment == null) {
                current.reviewMoments
            } else {
                current.reviewMoments + reviewMoment
            },
        )
    }

    /** Retira el botín más antiguo; null si no queda ninguno pendiente. */
    @Synchronized
    fun consumeReward(): ExpeditionReward? {
        val current: State = mutableState.value
        val reward: ExpeditionReward = current.rewards.firstOrNull() ?: return null
        mutableState.value = current.copy(rewards = current.rewards.drop(1))
        return reward
    }

    /** Retira el momento de review más antiguo; null si no queda ninguno pendiente. */
    @Synchronized
    fun consumeReviewMoment(): ReviewPromptInput? {
        val current: State = mutableState.value
        val moment: ReviewPromptInput = current.reviewMoments.firstOrNull() ?: return null
        mutableState.value = current.copy(reviewMoments = current.reviewMoments.drop(1))
        return moment
    }
}

class CompanionViewModel(application: Application) : AndroidViewModel(application) {
    val repository: CompanionRepository = AppServices.companions(application)
    private val economy = AppServices.repository(application)
    private val selection = SelectedPetStore(application)
    private val selected: MutableStateFlow<PetType> = MutableStateFlow(selection.load())
    val pet: StateFlow<PetType> = selected.asStateFlow()
    private val mutableStatus: MutableStateFlow<PetStatusSnapshot?> = MutableStateFlow(null)
    val status: StateFlow<PetStatusSnapshot?> = mutableStatus.asStateFlow()
    private val mutableMemories: MutableStateFlow<List<MemoryMoment>> = MutableStateFlow(emptyList())
    val memories: StateFlow<List<MemoryMoment>> = mutableMemories.asStateFlow()
    val error: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val busy: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val events: PendingCompanionEvents = PendingCompanionEvents()
    val pendingExpeditionEvents: StateFlow<PendingCompanionEvents.State> = events.state

    private val observationRevision = MutableStateFlow(0L)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val world: StateFlow<CompanionWorld> = restartableObservation(combine(selected, observationRevision) { pet, _ -> pet }, { pet ->
        combine(repository.dao.observeHome(pet.name.lowercase()), repository.dao.observePlacements(pet.name.lowercase()),
            repository.dao.observeInventory(), repository.dao.observeExpedition(), repository.sharedMoments(pet)
        ) { home, placements, inventory, expedition, moments ->
            CompanionWorld(home, placements, inventory, expedition, moments)
        }
    }, { error.value = true }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompanionWorld())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val journal: StateFlow<List<CompanionJournalEntity>> = restartableObservation(combine(selected, observationRevision) { pet, _ -> pet }, {
        repository.dao.observeJournal(it.name.lowercase())
    }, { error.value = true }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init { refresh() }

    fun refresh(): Unit {
        val previous: PetType = selected.value
        selected.value = selection.load()
        observationRevision.value += 1
        viewModelScope.launch {
            try {
                val current: PetType = runCatching { economy.ensureSelectedPetOwned() }
                    .getOrDefault(selection.load())
                if (current != previous) {
                    selected.value = current
                    PetService.syncAfterRestore(getApplication(), current)
                }
                repository.ensureHome(current)
                repository.refreshExpedition()
                val snapshot: PetStatusSnapshot = economy.getStatusSnapshot(current)
                if (pet.value == current) {
                    mutableStatus.value = snapshot
                    mutableMemories.value = economy.getMemories(current)
                }
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) { error.value = true }
        }
    }

    fun perform(action: suspend () -> Unit): Unit {
        if (busy.value) return
        busy.value = true
        error.value = false
        viewModelScope.launch {
            try { action(); refresh()
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) { error.value = true
            } finally { busy.value = false }
        }
    }

    fun depart(destination: ExpeditionDestination): Unit = perform {
        check(AppServices.careScenes(getApplication()).session.value == null)
        check(repository.startExpedition(pet.value, destination))
        PetService.stopPet(getApplication())
    }

    /** Consume el botín pendiente una sola vez; lo usa Aventuras al mostrarlo. */
    fun consumePendingExpeditionReward(): ExpeditionReward? = events.consumeReward()

    /** Consume el momento de review pendiente una sola vez; lo usa Aventuras al lanzarlo. */
    fun consumePendingReviewMoment(): ReviewPromptInput? = events.consumeReviewMoment()

    fun returnHome(expedition: CompanionExpeditionEntity, cancel: Boolean = false): Unit = perform {
        val reward: ExpeditionReward? = repository.finishExpeditionWithReward(expedition.requestId, cancel)
        check(cancel || reward != null)
        if (!cancel && reward != null) {
            // El review nunca debe impedir que se muestre el botín ya concedido:
            // si falla la lectura del estado se publica solo la recompensa.
            val reviewMoment: ReviewPromptInput? = try {
                val returnedPet: PetType = PetType.entries.first { it.name.lowercase() == expedition.petId }
                val home: CompanionHomeEntity = repository.dao.getHome(expedition.petId) ?: repository.ensureHome(returnedPet)
                val snapshot: PetStatusSnapshot = economy.getStatusSnapshot(returnedPet)
                ReviewPromptInput(
                    moment = ReviewMoment.EXPEDITION_REWARD,
                    firstSeenAt = home.adoptedAt,
                    bond = snapshot.bond,
                    careStreakDays = snapshot.careStreakDays,
                    eventAt = System.currentTimeMillis(),
                    petId = expedition.petId,
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            }
            // Una sola instantánea con la recompensa antes que el review: sin
            // colector (pestaña pausada/oculta o rotación) ambos quedan
            // pendientes en el ViewModel hasta que Aventuras los consuma.
            events.publish(reward, reviewMoment)
        }
        if (expedition.resumeDesktop && selection.load().name.lowercase() == expedition.petId &&
            android.provider.Settings.canDrawOverlays(getApplication())) PetService.requestPetChange(getApplication(), selection.load())
    }
}
