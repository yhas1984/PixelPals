package com.pixelpals.app.data.repository

import android.content.Context
import android.content.res.Configuration
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.core.care.PetCareState
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.PetNeedsEngine
import com.pixelpals.app.core.care.SystemTimeProvider
import com.pixelpals.app.core.care.TimeProvider
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.care.scene.isMedicineAvailable
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.BabyPackGuard
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.EvolutionResult
import com.pixelpals.app.core.stage.GrowthFeature
import com.pixelpals.app.core.stage.GrowthProgress
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.core.visuals.PetLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.catalog.PetCatalogItem
import com.pixelpals.app.data.catalog.StoreCatalogSnapshot
import com.pixelpals.app.data.catalog.PetCatalogPreviewPolicy
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.DailyTaskStateEntity
import com.pixelpals.app.database.OwnedProductEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.ProcessedPurchaseEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.treasure.TreasureBadge
import com.pixelpals.app.feature.treasure.TreasureCatalog
import com.pixelpals.app.feature.treasure.TreasureCollection
import com.pixelpals.app.feature.treasure.TreasureCollectionItem
import com.pixelpals.app.feature.treasure.TreasureCollectionSummary
import com.pixelpals.app.feature.treasure.TreasureDiscoveryResult
import com.pixelpals.app.feature.treasure.TreasureGiftResult
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.DailyTask
import com.pixelpals.app.status.MemoryMoment
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetPersonality
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import androidx.room.withTransaction
import androidx.appcompat.app.AppCompatDelegate
import kotlin.math.max
import kotlin.math.min

/** Only charge the balance and price reviewed by the user, inside the ownership transaction. */
data class CoinQuote(val balance: Int, val price: Int)

sealed interface CoinSpendResult {
    data object QuoteChanged : CoinSpendResult
    data object Purchased : CoinSpendResult
    data object AlreadyOwned : CoinSpendResult
    data object InsufficientFunds : CoinSpendResult
    data class Failure(val reason: String) : CoinSpendResult
}

class PixelPalsRepository(
    context: Context,
    database: AppDatabase? = null,
    timeProvider: TimeProvider = SystemTimeProvider,
) {
    private val appContext: Context = context.applicationContext
    private val db = database ?: AppDatabase.getDatabase(appContext)
    private val cosmeticPrefs = appContext.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE)
    private val coinPrefs = appContext.getSharedPreferences("pixelpals_coins", Context.MODE_PRIVATE)
    /** Serializa la lectura/actualización de la guarda monótona de día (L17). */
    private val dailyClockLock = Any()
    private val selectedPetStore = SelectedPetStore(appContext)
    private val growthStore = PetGrowthStore(appContext)
    private val timeProvider: TimeProvider = timeProvider
    private val petNeedsEngine = PetNeedsEngine(timeProvider)
    private data class PresentationContextCache(val localeTags: String, val context: Context)
    @Volatile private var presentationCache: PresentationContextCache? = null

    private val presentationContext: Context
        get() {
            // On API 33+ AppCompat delegates storage to the framework. Once
            // the last Activity is gone, AppCompat's in-memory delegate can
            // briefly be empty even though LocaleManager still has the
            // application selection. Read the framework source first so
            // repository work remains localized without an Activity host.
            val localeTags: String = applicationLocaleTags()
            if (localeTags.isBlank()) return appContext
            presentationCache?.takeIf { it.localeTags == localeTags }?.let { return it.context }
            val configuration = Configuration(appContext.resources.configuration).apply {
                setLocales(LocaleList.forLanguageTags(localeTags))
            }
            return appContext.createConfigurationContext(configuration).also { presentationCache = PresentationContextCache(localeTags, it) }
        }

    private fun applicationLocaleTags(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val frameworkTags = appContext.getSystemService(LocaleManager::class.java)
                ?.applicationLocales?.toLanguageTags().orEmpty()
            if (frameworkTags.isNotBlank()) return frameworkTags
        }
        return AppCompatDelegate.getApplicationLocales().toLanguageTags()
    }

    /** Monedero GLOBAL: las monedas son del jugador, no del pet (v1.6+). */
    private val walletId = "wallet"

    private val premiumPetProductIds = mapOf(
        PetType.ANGEL to "pet_angel_premium",
        PetType.DIABLILLO to "pet_diablillo_premium",
        PetType.YUKI to "pet_yuki_premium",
        PetType.TARO to "pet_taro_premium",
        PetType.MENTA to "pet_menta_premium",
        PetType.TELA to "pet_tela_premium",
        PetType.LUMI to "pet_lumi_premium"
    )

    /** Precio en monedas del monedero GLOBAL para desbloquear cada pet premium (null = solo IAP). */
    private val premiumPetCoinPrices = mapOf(
        PetType.ANGEL to 400,
        PetType.DIABLILLO to 350,
        PetType.YUKI to 500,
        PetType.TARO to 450,
        PetType.MENTA to 450,
        PetType.TELA to 550,
        PetType.LUMI to 600
    )

    /** Cosmético equipado por petId (null = ninguno). */
    fun getEquippedCosmetic(petId: String): String? =
        cosmeticPrefs.getString(petId, null)?.takeIf { it.isNotBlank() }

    /** Equipa (cosmeticId) o quita (null) el cosmético de un pet. */
    suspend fun setEquippedCosmetic(petId: String, cosmeticId: String?) {
        if (cosmeticId == null) {
            cosmeticPrefs.edit().remove(petId).apply()
            return
        }
        val cosmetic = com.pixelpals.app.data.catalog.CosmeticCatalog.findById(appContext, cosmeticId)
            ?: throw IllegalArgumentException("Unknown cosmetic: $cosmeticId")
        val owned: Boolean = db.withTransaction {
            db.ownedProductDao().getByProductId(cosmetic.productId)?.let(::isEligibleEntitlement) == true
        }
        if (!owned) throw IllegalStateException("Cosmetic is not owned: $cosmeticId")
        cosmeticPrefs.edit().putString(petId, cosmetic.id).apply()
    }

    /** true si el cosmético (por productId) ya fue comprado. */
    suspend fun isCosmeticOwned(productId: String): Boolean =
        db.ownedProductDao().getByProductId(productId)?.let(::isEligibleEntitlement) == true

    /** Compra un cosmético con monedas del monedero global de forma idempotente. */
    suspend fun purchaseCosmeticWithCoins(petId: String, cosmeticId: String, quote: CoinQuote? = null): CoinSpendResult {
        ensureWalletMigrated()
        val cosmetic = com.pixelpals.app.data.catalog.CosmeticCatalog.findById(appContext, cosmeticId)
            ?: return CoinSpendResult.Failure("Unknown cosmetic")
        if (cosmetic.retired) return CoinSpendResult.Failure("Cosmetic retired")
        val price = cosmetic.coinPrice ?: return CoinSpendResult.Failure("Cosmetic has no coin price")
        return purchaseProduct(cosmetic.productId, "cosmetic", price, quote)
    }

    /** One entitlement covers every stage. Do not spend if the bundled art cannot be read. */
    suspend fun purchaseLook(pet: PetType, look: PetLook, quote: CoinQuote? = null): CoinSpendResult {
        if (look.pet != pet) return CoinSpendResult.Failure("species")
        if (isCosmeticOwned(look.product)) return CoinSpendResult.AlreadyOwned
        if (!prepareLook(look)) return CoinSpendResult.Failure("artwork")
        ensureWalletMigrated()
        val duringPass = com.pixelpals.app.core.visuals.TrialAppearance.wears(pet)
        val result = purchaseProduct(look.product, "look", look.price, quote)
        if (duringPass && result == CoinSpendResult.Purchased) {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                look.saveSelection(appContext, true)
                com.pixelpals.app.feature.rewards.RewardCenter.resume()
            }
        }
        return result
    }

    private suspend fun prepareLook(look: PetLook): Boolean = withContext(Dispatchers.IO) {
        look.prepare(appContext.assets)
    }

    suspend fun equipLook(pet: PetType, look: PetLook, enabled: Boolean) {
        require(look.pet == pet)
        if (enabled) {
            check(isCosmeticOwned(look.product))
            check(prepareLook(look))
        }
        withContext(Dispatchers.IO) { look.saveSelection(appContext, enabled) }
    }

    private suspend fun purchaseProduct(productId: String, type: String, price: Int, quote: CoinQuote?): CoinSpendResult {
        return db.withTransaction {
            if (db.ownedProductDao().getByProductId(productId)
                    ?.let(::isEligibleEntitlement) == true
            ) {
                return@withTransaction CoinSpendResult.AlreadyOwned
            }
            val wallet = ensureBondEntity(walletId)
            if (quote != null && quote != CoinQuote(wallet.softCurrency, price)) return@withTransaction CoinSpendResult.QuoteChanged
            if (wallet.softCurrency < price) return@withTransaction CoinSpendResult.InsufficientFunds
            db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency - price))
            db.ownedProductDao().upsert(
                com.pixelpals.app.database.OwnedProductEntity(
                    productId = productId,
                    productType = type,
                    source = "soft_currency",
                    purchasedAt = System.currentTimeMillis(),
                )
            )
            CoinSpendResult.Purchased
        }
    }

    suspend fun getStatusSnapshot(petType: PetType): PetStatusSnapshot {
        return getStatusSnapshot(petIdOf(petType))
    }

    suspend fun getStatusSnapshot(petId: String): PetStatusSnapshot = db.withTransaction {
        ensureWalletMigrated()
        val statusEntity = ensureStatusEntity(petId)
        var bondEntity = ensureBondEntity(petId)
        if (db.companionDao().getExpedition()?.petId == petId) return@withTransaction toSnapshot(statusEntity, bondEntity)
        val reconciled = reconcileStatus(statusEntity)
        if (reconciled != statusEntity) {
            db.petStatusDao().upsert(reconciled)
        }
        if (hasRecovered(statusEntity, reconciled)) {
            bondEntity = bondEntity.copy(illnessRecoveries = bondEntity.illnessRecoveries + 1)
            db.petBondDao().upsert(bondEntity)
        }
        toSnapshot(reconciled, bondEntity)
    }

    suspend fun recordActiveMinute(petType: PetType): PetStatusSnapshot = db.withTransaction {
        val petId = petIdOf(petType)
        if (db.companionDao().getExpedition()?.petId == petId) return@withTransaction getStatusSnapshot(petId)
        val bond = ensureBondEntity(petId)
        db.petBondDao().upsert(bond.copy(activeMinutes = bond.activeMinutes + 1))
        getStatusSnapshot(petId)
    }

    suspend fun recordInteraction(petType: PetType): PetStatusSnapshot {
        val petId = petIdOf(petType)
        return db.withTransaction {
            if (db.companionDao().getExpedition()?.petId == petId) return@withTransaction getStatusSnapshot(petId)
            val currentStatus = reconcileStatus(ensureStatusEntity(petId))
            val currentBond = ensureBondEntity(petId)
            // Petting counts as the PET basic-care experience even during the bond cooldown.
            growthStore.recordBasicCare(petType, CareSceneAction.PET)
            if (
                currentBond.bondPoints > 0 &&
                System.currentTimeMillis() - currentStatus.lastInteractionAt < INTERACTION_REWARD_COOLDOWN_MS
            ) {
                return@withTransaction getStatusSnapshot(petId)
            }
            applyMutation(petId) {
                copy(
                    energy = (energy + 2).coerceAtMost(100),
                    lastInteractionAt = System.currentTimeMillis(),
                )
            }
            db.petBondDao().upsert(
                currentBond.copy(
                    bondPoints = (currentBond.bondPoints + 3).coerceAtMost(100),
                    memoriesUnlocked = max(
                        currentBond.memoriesUnlocked,
                        memoryCountForBond(currentBond.bondPoints + 3),
                    )
                )
            )
            // Re-leer tras el upsert: el snapshot de applyMutation se construyó con el
            // bond ANTES del +3, y el bond debe reflejarse en lo que ve el usuario.
            com.pixelpals.app.feature.home.CompanionLearning.record(db.companionDao(), petId, CareSceneAction.PET, timeProvider.getCurrentTimeMillis())
            getStatusSnapshot(petId)
        }
    }

    suspend fun applyCareAction(petType: PetType, action: CareAction): PetStatusSnapshot {
        val petId = petIdOf(petType)
        val taskId = taskIdFor(action)
        return db.withTransaction {
            if (db.companionDao().getExpedition()?.petId == petId) return@withTransaction getStatusSnapshot(petId)
            val isRewardEligible = action != CareAction.MEDICINE
            val isFirstCompletionToday = isRewardEligible && db.dailyTaskStateDao()
                .getTasksForDay(petId, todayKey())
                .none { it.taskId == taskId }
            if (action == CareAction.CHECK_IN && !isFirstCompletionToday) {
                return@withTransaction getStatusSnapshot(petId)
            }
            val currentBond = ensureBondEntity(petId)
            val currentStatus = reconcileStatus(ensureStatusEntity(petId))
            val caredStatus = petNeedsEngine.applyCare(currentStatus.toCareState(), action)
                .toEntity(currentStatus)
                .normalizeMood()
            db.petStatusDao().upsert(caredStatus)
            when (action) {
                CareAction.FEED -> growthStore.recordBasicCare(petType, CareSceneAction.FEED)
                CareAction.PLAY -> growthStore.recordBasicCare(petType, CareSceneAction.PLAY)
                CareAction.CLEAN -> growthStore.recordBasicCare(petType, CareSceneAction.CLEAN)
                CareAction.REST -> growthStore.recordBasicCare(petType, CareSceneAction.REST)
                CareAction.CHECK_IN, CareAction.MEDICINE -> Unit
            }
            if (isFirstCompletionToday) {
                val nextBondPoints = (currentBond.bondPoints + CARE_BOND_REWARD).coerceAtMost(100)
                db.petBondDao().upsert(
                    currentBond.copy(
                        bondPoints = nextBondPoints,
                        memoriesUnlocked = max(currentBond.memoriesUnlocked, memoryCountForBond(nextBondPoints))
                    )
                )
                completeDailyTask(petId, action)
            }
            if (hasRecovered(currentStatus, caredStatus)) {
                val recoveryBond = ensureBondEntity(petId)
                db.petBondDao().upsert(
                    recoveryBond.copy(illnessRecoveries = recoveryBond.illnessRecoveries + 1)
                )
            }
            CareSceneAction.entries.firstOrNull { it.careAction == action }?.let {
                com.pixelpals.app.feature.home.CompanionLearning.record(db.companionDao(), petId, it, timeProvider.getCurrentTimeMillis())
            }
            getStatusSnapshot(petId)
        }
    }

    /** Atomic before/after result for a completed visual action; no animation callback mutates twice. */
    suspend fun completeCareScene(petType: PetType, action: CareSceneAction): CareSceneResult = db.withTransaction {
        if (db.companionDao().getExpedition()?.petId == petIdOf(petType)) return@withTransaction CareSceneResult.Unavailable
        val before: PetStatusSnapshot = getStatusSnapshot(petType)
        if (action == CareSceneAction.MEDICINE && !isMedicineAvailable(before, System.currentTimeMillis())) {
            return@withTransaction CareSceneResult.Unavailable
        }
        val after: PetStatusSnapshot = if (action.careAction != null) {
            applyCareAction(petType, action.careAction)
        } else {
            recordInteraction(petType)
        }
        com.pixelpals.app.feature.home.CompanionLearning.record(db.companionDao(), petIdOf(petType), action, timeProvider.getCurrentTimeMillis())
        CareSceneResult.Completed(before, after)
    }

    /** Current growth stage and readiness for [petType], using the bond stored in the DB. */
    suspend fun getGrowthProgress(petType: PetType): GrowthProgress {
        val bond: Int = db.petBondDao().getByPetId(petIdOf(petType))?.bondPoints ?: 0
        return getGrowthProgress(petType, bond)
    }

    /**
     * Readiness using an already-loaded bond value (home/dashboard snapshots).
     * A BABY record without startedAt starts its week on first read.
     */
    fun getGrowthProgress(petType: PetType, bond: Int): GrowthProgress {
        if (!GrowthFeature.enabled) return GrowthRules.disabledProgress(petType)
        val now: Long = timeProvider.getCurrentTimeMillis()
        val startedAt: Long = growthStore.ensureStartedAt(petType, now)
        return GrowthRules.progress(
            pet = petType,
            stage = growthStore.stageOf(petType),
            bondPoints = bond,
            careMask = growthStore.careMask(petType),
            startedAt = startedAt,
            now = now,
        )
    }

    /**
     * User-confirmed BABY -> ADULT transition. Idempotent; readiness is validated
     * again at commit time and never gates any activity or reward.
     */
    suspend fun evolvePet(petType: PetType): EvolutionResult {
        if (!GrowthRules.supports(petType)) return EvolutionResult.Unsupported
        if (!GrowthFeature.enabled) return EvolutionResult.Unsupported
        val bond: Int = db.petBondDao().getByPetId(petIdOf(petType))?.bondPoints ?: 0
        val before: GrowthProgress = getGrowthProgress(petType, bond)
        if (before.stage == PetStage.ADULT) return EvolutionResult.AlreadyAdult(petType)
        if (!before.ready) return EvolutionResult.NotReady(before)
        val now: Long = timeProvider.getCurrentTimeMillis()
        val memory: ChildhoodActivity? = ChildhoodActivity.fromName(db.companionDao().childhoodActivity(
            petIdOf(petType), growthStore.startedAt(petType), now))
        val evolved: Boolean = withContext(Dispatchers.IO) { growthStore.completeEvolution(petType, now, memory) }
        if (!evolved) {
            val current: GrowthProgress = getGrowthProgress(petType, bond)
            return if (current.stage == PetStage.ADULT) EvolutionResult.AlreadyAdult(petType)
            else EvolutionResult.NotReady(current)
        }
        return EvolutionResult.Evolved(petType)
    }

    suspend fun purchaseDecorationWithCoins(id: String, quote: CoinQuote? = null): CoinSpendResult {
        val item: com.pixelpals.app.feature.home.Decoration = com.pixelpals.app.feature.home.DecorationCatalog.find(id)
            ?: return CoinSpendResult.Failure("Unknown decoration")
        if (item.expedition != null) return CoinSpendResult.Failure("Expedition reward")
        ensureWalletMigrated()
        return db.withTransaction {
            if (db.companionDao().getOwned(id) != null) return@withTransaction CoinSpendResult.AlreadyOwned
            val wallet: PetBondEntity = ensureBondEntity(walletId)
            if (quote != null && quote != CoinQuote(wallet.softCurrency, item.price)) return@withTransaction CoinSpendResult.QuoteChanged
            if (wallet.softCurrency < item.price) return@withTransaction CoinSpendResult.InsufficientFunds
            db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency - item.price))
            db.companionDao().own(com.pixelpals.app.database.DecorationInventoryEntity(id, timeProvider.getCurrentTimeMillis()))
            CoinSpendResult.Purchased
        }
    }

    internal suspend fun grantExpeditionTreasure(petId: String, emoji: String): TreasureDiscoveryResult {
        ensureWalletMigrated()
        return addTreasureInternal(petId, emoji)
    }

    suspend fun getDailyTasks(petType: PetType): List<DailyTask> {
        val petId = petIdOf(petType)
        val today = todayKey()
        val completedIds = db.dailyTaskStateDao().getTasksForDay(petId, today).map { it.taskId }.toSet()
        return listOf(
            DailyTask(
                "check_in",
                presentationContext.getString(R.string.daily_task_check_in_title),
                presentationContext.getString(R.string.daily_task_check_in_description),
                8,
                "check_in" in completedIds,
            ),
            DailyTask(
                "feed",
                presentationContext.getString(R.string.daily_task_feed_title),
                presentationContext.getString(R.string.daily_task_feed_description),
                14,
                "feed" in completedIds,
            ),
            DailyTask(
                "play",
                presentationContext.getString(R.string.daily_task_play_title),
                presentationContext.getString(R.string.daily_task_play_description),
                14,
                "play" in completedIds,
            ),
            DailyTask(
                "clean",
                presentationContext.getString(R.string.daily_task_clean_title),
                presentationContext.getString(R.string.daily_task_clean_description),
                12,
                "clean" in completedIds,
            ),
            DailyTask(
                "rest",
                presentationContext.getString(R.string.daily_task_rest_title),
                presentationContext.getString(R.string.daily_task_rest_description),
                10,
                "rest" in completedIds,
            ),
        )
    }

    suspend fun getMemories(petType: PetType): List<MemoryMoment> {
        val petId = petIdOf(petType)
        val bond = ensureBondEntity(petId)
        val snapshot = getStatusSnapshot(petId)
        val firstSeenAt: Long = bond.firstSeenAt.takeIf { it > 0L }
            ?: db.companionDao().getHome(petId)?.adoptedAt?.takeIf { it > 0L }
            ?: 0L
        val firstDay = if (firstSeenAt > 0L) {
            val date = java.time.Instant.ofEpochMilli(firstSeenAt)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
            presentationContext.getString(
                R.string.memory_first_day_since,
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                    .withLocale(currentLocale())
                    .format(date),
            )
        } else presentationContext.getString(R.string.memory_first_day_default)
        val memories = mutableListOf(
            MemoryMoment(
                "first_day",
                presentationContext.getString(R.string.memory_first_day_title),
                firstDay,
            )
        )
        if (snapshot.bond >= 15) {
            memories += MemoryMoment(
                "bond_15",
                presentationContext.getString(R.string.memory_bond_15_title),
                presentationContext.getString(R.string.memory_bond_15_subtitle),
            )
        }
        if (snapshot.careStreakDays >= 3) {
            memories += MemoryMoment(
                "streak_3",
                presentationContext.getString(R.string.memory_streak_3_title),
                presentationContext.getString(
                    R.string.memory_streak_3_subtitle,
                    snapshot.careStreakDays,
                ),
            )
        }
        if (snapshot.bond >= 35) {
            memories += MemoryMoment(
                "bond_35",
                presentationContext.getString(R.string.memory_bond_35_title),
                presentationContext.getString(R.string.memory_bond_35_subtitle),
            )
        }
        if (snapshot.memoriesUnlocked >= 3) {
            memories += MemoryMoment(
                "bond_50",
                presentationContext.getString(R.string.memory_bond_50_title),
                presentationContext.getString(R.string.memory_bond_50_subtitle),
            )
        }
        if (snapshot.careStreakDays >= 7) {
            memories += MemoryMoment(
                "streak_7",
                presentationContext.getString(R.string.memory_streak_7_title),
                presentationContext.getString(R.string.memory_streak_7_subtitle),
            )
        }
        if (bond.illnessRecoveries > 0) {
            memories += MemoryMoment(
                "first_recovery",
                presentationContext.getString(R.string.memory_first_recovery_title),
                presentationContext.getString(R.string.memory_first_recovery_subtitle),
            )
        }
        val collectionState: TreasureCollectionStateEntity? = db.treasureCollectionStateDao().getState()
        if (collectionState?.finalCollectorPetId == petId && collectionState.completedAt > 0L) {
            memories += MemoryMoment(
                "treasure_collection_complete",
                presentationContext.getString(R.string.memory_treasure_collection_title),
                presentationContext.getString(R.string.memory_treasure_collection_subtitle),
            )
        }
        return memories
    }

    suspend fun getCatalog(selectedType: PetType): List<PetCatalogItem> =
        getStoreCatalog(selectedType).pets

    suspend fun getStoreCatalog(selectedType: PetType): StoreCatalogSnapshot {
        val ownedProducts = db.ownedProductDao().getAll()
            .filter(::isEligibleEntitlement).mapTo(hashSetOf()) { it.productId }
        val adoptedPets: Set<String> = db.companionDao().getAllHomes()
            .filter { it.adoptedAt > 0L }
            .map { it.petId }
            .toSet()
        val pets = PetType.entries.map { petType ->
            val productId = premiumPetProductIds[petType]
            val owned = productId == null || productId in ownedProducts
            val state = when {
                // A revoked premium pet must never stay SELECTED just because it is
                // the stored selection; fall back to LOCKED so the UI can offer recovery.
                !owned -> CatalogItemState.LOCKED
                petType == selectedType -> CatalogItemState.SELECTED
                owned -> CatalogItemState.OWNED
                else -> CatalogItemState.LOCKED
            }
            val previewStage: PetStage = PetCatalogPreviewPolicy.stageFor(
                currentStage = PetStageRegistry.stageOf(petType),
                hasRecord = growthStore.hasRecord(petType),
                isAdopted = petIdOf(petType) in adoptedPets,
                growthEnabled = GrowthFeature.enabled,
                packComplete = BabyPackGuard.isComplete(appContext.assets, petType),
            )
            PetCatalogItem(
                id = petIdOf(petType),
                displayName = presentationContext.getString(petType.displayNameResId),
                description = presentationContext.getString(petType.descriptionResId),
                previewResId = PetStageVisuals.iconRes(petType, previewStage),
                petType = petType,
                productId = productId,
                isPremium = productId != null,
                state = state,
                coinPrice = premiumPetCoinPrices[petType],
                previewStage = previewStage,
                badge = when {
                    productId != null -> presentationContext.getString(R.string.selection_premium_badge)
                    petType == selectedType -> presentationContext.getString(R.string.store_badge_current)
                    else -> presentationContext.getString(R.string.store_badge_base)
                }
            )
        }
        return StoreCatalogSnapshot(pets, ownedProducts)
    }

    suspend fun grantOwnedProduct(productId: String, source: String) {
        grantOwnedProductInternal(productId, source)
    }

    /**
     * Records and fulfills one Play purchase exactly once on this device.
     * The ledger row and the wallet/entitlement update share one transaction.
     */
    suspend fun grantPlayPurchaseOnce(
        purchaseToken: String,
        productId: String,
        quantity: Int,
        purchaseTime: Long,
        source: String,
    ): Boolean {
        if (purchaseToken.isBlank() || quantity <= 0) return false
        ensureWalletMigrated()
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val inserted = db.processedPurchaseDao().insert(
                ProcessedPurchaseEntity(
                    purchaseToken = purchaseToken,
                    productId = productId,
                    quantity = quantity,
                    purchaseTime = purchaseTime,
                    source = source,
                    grantedAt = now,
                    lastSeenAt = now,
                )
            )
            val coinProduct = com.pixelpals.app.data.catalog.CoinProduct.CATALOG
                .firstOrNull { it.productId == productId }
            if (inserted == -1L) {
                // A fresh Play query can confirm a previously removed entitlement. A late
                // callback alone cannot undo a revocation or credit a wallet a second time.
                if (coinProduct != null || source !in setOf("reconcile", "watchdog") ||
                    isProductOwned(productId)) return@withTransaction false
                grantOwnedProductInternal(productId, source)
                return@withTransaction true
            }
            if (coinProduct != null) {
                val amount = (coinProduct.coinAmount.toLong() * quantity)
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()
                val wallet = ensureBondEntity(walletId)
                db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency + amount))
            } else {
                grantOwnedProductInternal(productId, source)
            }
            true
        }
    }

    suspend fun markPlayPurchaseConsumed(purchaseToken: String) {
        if (purchaseToken.isBlank()) return
        db.processedPurchaseDao().markConsumed(purchaseToken)
    }

    suspend fun markPlayPurchaseSeen(purchaseToken: String, productId: String) {
        if (purchaseToken.isBlank() || productId.isBlank()) return
        db.processedPurchaseDao().markSeen(purchaseToken, productId)
    }

    suspend fun markPlayPurchaseAcknowledged(purchaseToken: String, productId: String) {
        if (purchaseToken.isBlank() || productId.isBlank()) return
        db.processedPurchaseDao().markAcknowledged(purchaseToken, productId)
    }

    suspend fun reconcilePlayEntitlements(activeProductIds: Set<String>) {
        // An empty query is ambiguous (Play account switch, cache, offline).
        // Revoking on it would erase legitimate paid entitlements; wait for a
        // conclusive list (or server evidence) instead.
        if (activeProductIds.isEmpty()) return
        db.withTransaction {
            db.ownedProductDao().deletePlayEntitlementsNotIn(activeProductIds.toList())
        }
    }

    private suspend fun grantOwnedProductInternal(productId: String, source: String) {
        val existing = db.ownedProductDao().getByProductId(productId)
        // Never overwrite a coin purchase with a Play entitlement: if Play is later
        // revoked/refunded, the coins spent must keep the product owned.
        if (existing?.let(::isEligibleEntitlement) == true && existing.source == "soft_currency" && source != "soft_currency") {
            return
        }
        val productType = when {
            productId.startsWith("acc_") -> "accessory"
            productId.startsWith("pet_") -> "pet"
            productId.startsWith("coins_") -> "currency"
            productId.startsWith("pack_") -> "bundle"
            else -> "bundle"
        }
        db.ownedProductDao().upsert(
            OwnedProductEntity(
                productId = productId,
                productType = productType,
                source = source,
                purchasedAt = System.currentTimeMillis(),
                restoredAt = if (source == "restore" || source == "reconcile") {
                    System.currentTimeMillis()
                } else {
                    null
                }
            )
        )
    }

    suspend fun isProductOwned(productId: String): Boolean {
        return db.ownedProductDao().getByProductId(productId)?.let(::isEligibleEntitlement) == true
    }

    /** True when the pet is base or its premium entitlement is owned on this device. */
    suspend fun isPetUnlocked(petType: PetType): Boolean {
        val productId: String = premiumPetProductIds[petType] ?: return true
        return isProductOwned(productId)
    }

    /**
     * Compra un pet premium con monedas del MONEDERO GLOBAL.
     * Devuelve un resultado tipado y nunca descuenta dos veces el mismo derecho.
     */
    suspend fun purchasePetWithCoins(petType: PetType): CoinSpendResult {
        ensureWalletMigrated()
        val productId = premiumPetProductIds[petType]
            ?: return CoinSpendResult.Failure("Pet is not purchasable")
        val price = premiumPetCoinPrices[petType]
            ?: return CoinSpendResult.Failure("Pet has no coin price")
        return db.withTransaction {
            val existing = db.ownedProductDao().getByProductId(productId)
            if (existing?.let(::isEligibleEntitlement) == true) {
                return@withTransaction CoinSpendResult.AlreadyOwned
            }
            val wallet = ensureBondEntity(walletId)
            if (wallet.softCurrency < price) return@withTransaction CoinSpendResult.InsufficientFunds
            db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency - price))
            db.ownedProductDao().upsert(
                OwnedProductEntity(
                    productId = productId,
                    productType = "pet",
                    source = "soft_currency",
                    purchasedAt = System.currentTimeMillis(),
                )
            )
            CoinSpendResult.Purchased
        }
    }

    /** Returns the selected pet, falling back to the base pet when its entitlement was revoked. */
    suspend fun ensureSelectedPetOwned(): PetType {
        val selected: PetType = selectedPetStore.load()
        if (isPetUnlocked(selected)) return selected
        val fallback: PetType = PetType.CORGI
        selectedPetStore.save(fallback)
        return fallback
    }

    /** True while [petType] is away on an expedition (care, gifts and reminder state are paused). */
    suspend fun isPetOnExpedition(petType: PetType): Boolean =
        db.companionDao().getExpedition()?.petId == petIdOf(petType)

    /**
     * Otorga monedas al MONEDERO GLOBAL (las monedas son del jugador, no del pet).
     * El parámetro [petType] se conserva por compatibilidad de llamadas.
     */
    suspend fun grantCoins(petType: PetType?, amount: Int) {
        ensureWalletMigrated()
        db.withTransaction {
            val bond = ensureBondEntity(walletId)
            db.petBondDao().upsert(bond.copy(softCurrency = Math.addExact(bond.softCurrency, amount)))
        }
    }

    /**
     * Compra un pack de monedas (IAP real): las monedas van al monedero global.
     */
    suspend fun grantCoinPack(coinProduct: com.pixelpals.app.data.catalog.CoinProduct, petType: PetType?, source: String) {
        ensureWalletMigrated()
        db.withTransaction {
            val bond = ensureBondEntity(walletId)
            db.petBondDao().upsert(bond.copy(softCurrency = bond.softCurrency + coinProduct.coinAmount))
        }
    }

    /** Lee el balance del MONEDERO GLOBAL. */
    suspend fun getCoinBalance(petType: PetType?): Int {
        ensureWalletMigrated()
        return db.withTransaction { ensureBondEntity(walletId).softCurrency }
    }

    /**
     * Fusión ÚNICA (v1.6): las monedas guardadas por pet (bug anterior) se
     * suman al monedero global y los saldos por pet se ponen a 0.
     * Idempotente vía flag en preferencias.
     */
    private suspend fun ensureWalletMigrated() {
        val key = "coins_wallet_migrated_v1"
        if (coinPrefs.getBoolean(key, false)) return
        db.withTransaction {
            val bonds = db.petBondDao().getAll()
            val total = bonds.filter { it.petId != walletId }.sumOf { it.softCurrency }
            bonds.filter { it.petId != walletId && it.softCurrency > 0 }.forEach {
                db.petBondDao().upsert(it.copy(softCurrency = 0))
            }
            val wallet = db.petBondDao().getByPetId(walletId) ?: PetBondEntity(petId = walletId)
            db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency + total))
        }
        coinPrefs.edit().putBoolean(key, true).apply()
    }

    fun getPersonality(petType: PetType): PetPersonality {
        return when (petType) {
            PetType.BLOOP -> PetPersonality.DREAMY
            PetType.CORGI -> PetPersonality.LOYAL
            PetType.GINGER -> PetPersonality.ELEGANT
            PetType.ANGEL -> PetPersonality.ANGELIC
            PetType.PATITO -> PetPersonality.CURIOUS
            PetType.DIABLILLO -> PetPersonality.CHAOTIC
            PetType.MOKI -> PetPersonality.CURIOUS
            PetType.YUKI -> PetPersonality.SWEET
            PetType.TARO -> PetPersonality.ELEGANT
            PetType.MENTA -> PetPersonality.DREAMY
            PetType.TELA -> PetPersonality.CHAOTIC
            PetType.LUMI -> PetPersonality.DREAMY
        }
    }

    private suspend fun completeDailyTask(petId: String, action: CareAction) = db.withTransaction {
        val taskId = taskIdFor(action)
        val dayKey = todayKey()
        val existing = db.dailyTaskStateDao().getTasksForDay(petId, dayKey).associateBy { it.taskId }
        if (existing.containsKey(taskId)) return@withTransaction
        val reward = when (taskId) {
            "feed", "play" -> 14
            "clean" -> 12
            "rest" -> 10
            else -> 8
        }
        db.dailyTaskStateDao().upsert(
            DailyTaskStateEntity(
                id = "$petId:$dayKey:$taskId",
                petId = petId,
                taskId = taskId,
                dayKey = dayKey,
                completedAt = System.currentTimeMillis(),
                rewardCoins = reward
            )
        )
        val bond = ensureBondEntity(petId)
        var streak = bond.careStreakDays
        var lastCompletionDay = bond.lastDailyCompletionDay
        val tasks = db.dailyTaskStateDao().getTasksForDay(petId, dayKey)
        if (tasks.size >= 3 && lastCompletionDay != dayKey) {
            streak = if (lastCompletionDay.isNotBlank() && daysBetween(lastCompletionDay, dayKey) == 1L) {
                bond.careStreakDays + 1
            } else {
                1
            }
            lastCompletionDay = dayKey
        }
        db.petBondDao().upsert(
            bond.copy(
                careStreakDays = streak,
                lastCheckInDay = if (taskId == "check_in") dayKey else bond.lastCheckInDay,
                lastDailyCompletionDay = lastCompletionDay
            )
        )
        // La recompensa en monedas va al MONEDERO GLOBAL (v1.6+).
        ensureWalletMigrated()
        val wallet = ensureBondEntity(walletId)
        db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency + reward))
    }

    private suspend fun applyMutation(
        petId: String,
        mutation: PetStatusEntity.() -> PetStatusEntity
    ): PetStatusSnapshot = db.withTransaction {
        val current = reconcileStatus(ensureStatusEntity(petId))
        val mutated = mutation(current).normalizeMood()
        db.petStatusDao().upsert(mutated)
        toSnapshot(mutated, ensureBondEntity(petId))
    }

    private fun PetStatusEntity.normalizeMood(): PetStatusEntity {
        val resolvedMood = deriveMood(this)
        val resolvedHealth = ((energy + satiety + hygiene) / 3).coerceIn(20, 100)
        return copy(health = resolvedHealth, mood = resolvedMood.name)
    }

    private suspend fun ensureStatusEntity(petId: String): PetStatusEntity {
        val now = timeProvider.getCurrentTimeMillis()
        return db.petStatusDao().getByPetId(petId) ?: PetStatusEntity(
            petId = petId,
            lastUpdatedAt = now,
            lastInteractionAt = now,
        ).normalizeMood().also {
            db.petStatusDao().upsert(it)
        }
    }

    private suspend fun ensureBondEntity(petId: String): PetBondEntity {
        return db.petBondDao().getByPetId(petId) ?: PetBondEntity(
            petId = petId,
            firstSeenAt = if (petId == walletId) 0L else timeProvider.getCurrentTimeMillis(),
        ).also {
            db.petBondDao().upsert(it)
        }
    }

    private suspend fun toSnapshot(status: PetStatusEntity, bond: PetBondEntity): PetStatusSnapshot {
        val bondLevel = bond.bondPoints.coerceIn(0, 100)
        val mood = runCatching { PetMood.valueOf(status.mood) }.getOrElse { deriveMood(status) }
        val condition = runCatching { PetCondition.valueOf(status.condition) }.getOrDefault(PetCondition.HEALTHY)
        // Coins live in the global wallet row (v1.6+); per-pet softCurrency is legacy 0.
        val walletBalance: Int = ensureBondEntity(walletId).softCurrency
        return PetStatusSnapshot(
            petId = status.petId,
            health = status.health,
            energy = status.energy,
            hunger = status.satiety,
            hygiene = status.hygiene,
            bond = bondLevel,
            mood = mood,
            careStreakDays = bond.careStreakDays,
            softCurrency = walletBalance,
            dominantSuggestion = dominantSuggestionFor(status, mood),
            memoriesUnlocked = max(bond.memoriesUnlocked, memoryCountForBond(bondLevel)),
            condition = condition,
            recoveryProgress = status.recoveryProgress,
            medicineAvailableAt = petNeedsEngine.getMedicineAvailableAt(status.toCareState()),
            lastInteractionAt = status.lastInteractionAt,
        )
    }

    private fun dominantSuggestionFor(status: PetStatusEntity, mood: PetMood): CareAction {
        val condition = runCatching { PetCondition.valueOf(status.condition) }.getOrDefault(PetCondition.HEALTHY)
        return when {
            condition == PetCondition.SICK && timeProvider.getCurrentTimeMillis() >= petNeedsEngine.getMedicineAvailableAt(status.toCareState()) -> CareAction.MEDICINE
            status.satiety < 45 -> CareAction.FEED
            status.hygiene < 50 -> CareAction.CLEAN
            status.energy < 45 -> CareAction.REST
            mood == PetMood.BORED -> CareAction.PLAY
            else -> CareAction.CHECK_IN
        }
    }

    private fun deriveMood(entity: PetStatusEntity): PetMood {
        val health = entity.health
        val energy = entity.energy
        val satiety = entity.satiety
        val hygiene = entity.hygiene
        val hoursWithoutAttention = if (isCareActive(entity.petId)) {
            max(
                0L,
                ChronoUnit.HOURS.between(
                    epochMillisToDateTime(entity.lastInteractionAt),
                    epochMillisToDateTime(timeProvider.getCurrentTimeMillis())
                )
            )
        } else {
            0L
        }
        return when {
            satiety < 35 -> PetMood.HUNGRY
            energy < 35 -> PetMood.SLEEPY
            hygiene < 40 -> PetMood.DIRTY
            health > 88 && energy > 70 && satiety > 65 -> PetMood.EXCITED
            hoursWithoutAttention >= 6 -> PetMood.BORED
            health > 70 -> PetMood.HAPPY
            else -> PetMood.BORED
        }
    }

    fun moodLabel(mood: PetMood): String {
        return presentationContext.getString(
            when (mood) {
                PetMood.HAPPY -> R.string.mood_happy
                PetMood.SLEEPY -> R.string.mood_sleepy
                PetMood.HUNGRY -> R.string.mood_hungry
                PetMood.DIRTY -> R.string.mood_dirty
                PetMood.BORED -> R.string.mood_bored
                PetMood.EXCITED -> R.string.mood_excited
            }
        )
    }

    fun careActionLabel(action: CareAction): String {
        return presentationContext.getString(
            when (action) {
                CareAction.FEED -> R.string.action_feed
                CareAction.CLEAN -> R.string.action_clean
                CareAction.PLAY -> R.string.action_play
                CareAction.REST -> R.string.action_rest
                CareAction.CHECK_IN -> R.string.action_check_in
                CareAction.MEDICINE -> R.string.action_medicine
            }
        )
    }

    fun personalityLabel(personality: PetPersonality): String {
        return presentationContext.getString(
            when (personality) {
                PetPersonality.SWEET -> R.string.personality_sweet
                PetPersonality.DREAMY -> R.string.personality_dreamy
                PetPersonality.BOUNCY -> R.string.personality_bouncy
                PetPersonality.LOYAL -> R.string.personality_loyal
                PetPersonality.ELEGANT -> R.string.personality_elegant
                PetPersonality.ANGELIC -> R.string.personality_angelic
                PetPersonality.CURIOUS -> R.string.personality_curious
                PetPersonality.CHAOTIC -> R.string.personality_chaotic
            }
        )
    }

    fun dashboardCompanionLine(petType: PetType, snapshot: PetStatusSnapshot): String {
        return presentationContext.getString(
            R.string.dashboard_companion_line_format,
            presentationContext.getString(petType.displayNameResId),
            moodLabel(snapshot.mood),
            personalityLabel(getPersonality(petType)),
        )
    }

    fun selectionSpotlight(petType: PetType, snapshot: PetStatusSnapshot): String {
        return presentationContext.getString(
            R.string.selection_spotlight_format,
            presentationContext.getString(petType.displayNameResId),
            moodLabel(snapshot.mood),
            careActionLabel(snapshot.dominantSuggestion),
        )
    }

    fun premiumPetPerk(petType: PetType): String {
        return presentationContext.getString(
            when (petType) {
                PetType.ANGEL -> R.string.premium_pet_perk_angel
                PetType.DIABLILLO -> R.string.premium_pet_perk_diablillo
                PetType.LUMI -> R.string.premium_pet_perk_lumi
                else -> R.string.premium_pet_perk_default
            }
        )
    }

    private fun isEligibleEntitlement(product: OwnedProductEntity): Boolean {
        return BuildConfig.DEBUG || product.source !in setOf("debug_preview", "preview_unlock")
    }

    private fun petIdOf(petType: PetType): String {
        return when (petType) {
            PetType.BLOOP -> "bloop"
            PetType.CORGI -> "corgi"
            PetType.GINGER -> "ginger"
            PetType.ANGEL -> "angel"
            PetType.PATITO -> "patito"
            PetType.DIABLILLO -> "diablillo"
            PetType.MOKI -> "moki"
            PetType.YUKI -> "yuki"
            PetType.TARO -> "taro"
            PetType.MENTA -> "menta"
            PetType.TELA -> "tela"
            PetType.LUMI -> "lumi"
        }
    }

    private fun taskIdFor(action: CareAction): String {
        return when (action) {
            CareAction.FEED -> "feed"
            CareAction.CLEAN -> "clean"
            CareAction.PLAY -> "play"
            CareAction.REST -> "rest"
            CareAction.CHECK_IN -> "check_in"
            CareAction.MEDICINE -> "medicine"
        }
    }

    private fun reconcileStatus(entity: PetStatusEntity): PetStatusEntity {
        val isActive = isCareActive(entity.petId)
        val state = if (isActive) freezeInactiveElapsedTime(entity.toCareState()) else entity.toCareState()
        val reconciled = petNeedsEngine.reconcile(state, isActive)
        return reconciled.toEntity(entity).normalizeMood()
    }

    private fun freezeInactiveElapsedTime(state: PetCareState): PetCareState {
        val selectedAt = selectedPetStore.getSelectedAt() ?: return state
        if (selectedAt <= state.lastUpdatedAt) return state
        val inactiveDuration = selectedAt - state.lastUpdatedAt
        return state.copy(
            conditionStartedAt = shiftTimestamp(state.conditionStartedAt, inactiveDuration),
            criticalNeedsStartedAt = shiftTimestamp(state.criticalNeedsStartedAt, inactiveDuration),
            lastUpdatedAt = selectedAt,
            lastInteractionAt = shiftTimestamp(state.lastInteractionAt, inactiveDuration),
            lastCareAt = shiftTimestamp(state.lastCareAt, inactiveDuration),
            lastMedicineAt = shiftTimestamp(state.lastMedicineAt, inactiveDuration),
        )
    }

    private fun shiftTimestamp(timestamp: Long, duration: Long): Long {
        return if (timestamp > 0L) timestamp + duration else 0L
    }

    private fun hasRecovered(before: PetStatusEntity, after: PetStatusEntity): Boolean {
        val previous = runCatching { PetCondition.valueOf(before.condition) }.getOrDefault(PetCondition.HEALTHY)
        val current = runCatching { PetCondition.valueOf(after.condition) }.getOrDefault(PetCondition.HEALTHY)
        return previous in setOf(PetCondition.SICK, PetCondition.RECOVERING) && current == PetCondition.HEALTHY
    }

    private fun isCareActive(petId: String): Boolean {
        return petIdOf(selectedPetStore.load()) == petId && (selectedPetStore.isPetEnabled() ||
            com.pixelpals.app.core.services.AppServices.careScenes(appContext).roomOwners.value.isNotEmpty())
    }

    private fun PetStatusEntity.toCareState(): PetCareState = PetCareState(
        energy = energy,
        satiety = satiety,
        hygiene = hygiene,
        condition = runCatching { PetCondition.valueOf(condition) }.getOrDefault(PetCondition.HEALTHY),
        conditionStartedAt = conditionStartedAt,
        criticalNeedsStartedAt = criticalNeedsStartedAt,
        recoveryProgress = recoveryProgress.coerceIn(0, 100),
        lastUpdatedAt = lastUpdatedAt,
        lastInteractionAt = lastInteractionAt,
        lastCareAt = lastCareAt,
        lastMedicineAt = lastMedicineAt,
    )

    private fun PetCareState.toEntity(source: PetStatusEntity): PetStatusEntity = source.copy(
        energy = energy,
        satiety = satiety,
        hygiene = hygiene,
        condition = condition.name,
        conditionStartedAt = conditionStartedAt,
        criticalNeedsStartedAt = criticalNeedsStartedAt,
        recoveryProgress = recoveryProgress,
        lastUpdatedAt = lastUpdatedAt,
        lastInteractionAt = lastInteractionAt,
        lastCareAt = lastCareAt,
        lastMedicineAt = lastMedicineAt,
    )

    private fun memoryCountForBond(bondPoints: Int): Int {
        return when {
            bondPoints >= 70 -> 3
            bondPoints >= 35 -> 2
            bondPoints >= 12 -> 1
            else -> 0
        }
    }

    /**
     * Día local efectivo para las recompensas diarias (tareas y regalo de tesoros).
     *
     * Guarda monótona (L17): se persiste el último día visto en `pixelpals_coins`
     * (`daily_clock_last_day`) y se usa el máximo entre el día local real y ese último
     * día. Si el reloj del dispositivo retrocede, un día ya cobrado no se puede volver a
     * cobrar; tampoco se pueden cobrar días anteriores a los ya vistos.
     *
     * Se guarda en `pixelpals_coins` (las mismas prefs que el monedero) para que el
     * estado de economía se reinicie junto y para que los tests que limpian esas prefs
     * partan de un reloj limpio.
     *
     * Limitación offline: sin servidor no se puede impedir que un usuario adelante el
     * reloj y cobre días futuros; esta guarda solo protege frente a retrocesos (incluidos
     * cambios de zona horaria hacia atrás). Un salto hacia delante no se revierte al
     * volver a la fecha real.
     */
    private fun todayKey(): String = monotonicLocalDay().toString()

    private fun monotonicLocalDay(): LocalDate = synchronized(dailyClockLock) {
        val actualDay: LocalDate = java.time.Instant.ofEpochMilli(timeProvider.getCurrentTimeMillis())
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
        val storedDay: LocalDate? = coinPrefs.getString(KEY_DAILY_CLOCK_LAST_DAY, null)?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()
        }
        val effectiveDay: LocalDate = if (storedDay != null && storedDay.isAfter(actualDay)) {
            storedDay
        } else {
            actualDay
        }
        if (storedDay != effectiveDay) {
            // commit() para que la guarda sobreviva a un cierre inmediato del proceso.
            coinPrefs.edit().putString(KEY_DAILY_CLOCK_LAST_DAY, effectiveDay.toString()).commit()
        }
        effectiveDay
    }

    private fun currentLocale(): Locale = presentationContext.resources.configuration.locales[0]

    private fun daysBetween(fromDay: String, toDay: String): Long {
        return runCatching {
            ChronoUnit.DAYS.between(LocalDate.parse(fromDay), LocalDate.parse(toDay))
        }.getOrDefault(Long.MAX_VALUE)
    }

    private fun epochMillisToDateTime(epochMillis: Long) = java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()

    suspend fun getTreasureCollection(petType: PetType): TreasureCollection {
        ensureWalletMigrated()
        return db.withTransaction {
            val petId: String = petIdOf(petType)
            val treasures: List<TreasureItem> = db.treasureDao().getAllTreasuresSnapshot()
            val treasureByEmoji: Map<String, TreasureItem> = treasures.associateBy { item -> item.emoji }
            val discoveredCount: Int = TreasureCatalog.all.count { definition ->
                (treasureByEmoji[definition.emoji]?.totalFound ?: 0) > 0
            }
            reconcileTreasureMilestones(
                discoveredCount = discoveredCount,
                completionPetId = petId,
                completionTime = treasures.maxOfOrNull { item -> item.lastFoundAt } ?: 0L,
            )
            val bond: PetBondEntity = ensureBondEntity(petId)
            val isPetActive: Boolean = isCareActive(petId) &&
                db.companionDao().getExpedition()?.petId != petId
            val hasGiftedToday: Boolean = bond.lastTreasureGiftDay == todayKey()
            val favorites: Set<String> = TreasureCatalog.getFavorites(getPersonality(petType))
            val canGiftToday: Boolean = isPetActive && !hasGiftedToday
            val items: List<TreasureCollectionItem> = TreasureCatalog.all.map { definition ->
                val stored: TreasureItem? = treasureByEmoji[definition.emoji]
                val inventoryCount: Int = stored?.count?.coerceAtLeast(0) ?: 0
                val totalFound: Int = stored?.totalFound?.coerceAtLeast(0) ?: 0
                TreasureCollectionItem(
                    id = definition.id,
                    emoji = definition.emoji,
                    name = presentationContext.getString(definition.nameResourceId),
                    story = presentationContext.getString(definition.storyResourceId),
                    hint = presentationContext.getString(definition.hintResourceId),
                    inventoryCount = inventoryCount,
                    totalFound = totalFound,
                    lastFoundAt = stored?.lastFoundAt ?: 0L,
                    isFavorite = definition.emoji in favorites,
                    canGift = canGiftToday && totalFound > 0 && inventoryCount > 0,
                )
            }
            val nextBadge: TreasureBadge? = TreasureBadge.getNext(discoveredCount)
            TreasureCollection(
                summary = TreasureCollectionSummary(
                    discoveredCount = discoveredCount,
                    totalCount = TreasureCatalog.all.size,
                    badge = TreasureBadge.getForProgress(discoveredCount),
                    nextMilestone = nextBadge?.milestone,
                    nextRewardCoins = nextBadge?.rewardCoins,
                    isPetActive = isPetActive,
                    hasGiftedToday = hasGiftedToday,
                    currentBond = bond.bondPoints.coerceIn(0, 100),
                ),
                items = items,
            )
        }
    }

    suspend fun giftTreasure(
        petType: PetType,
        treasureId: String,
        acceptsNoBondReward: Boolean = false,
    ): TreasureGiftResult = db.withTransaction {
        val petId: String = petIdOf(petType)
        if (!isCareActive(petId) || db.companionDao().getExpedition()?.petId == petId) {
            return@withTransaction TreasureGiftResult.PetNotActive
        }
        val definition = TreasureCatalog.getById(treasureId)
            ?: TreasureCatalog.getByEmoji(treasureId)
            ?: return@withTransaction TreasureGiftResult.TreasureUnavailable
        val bond: PetBondEntity = ensureBondEntity(petId)
        val dayKey: String = todayKey()
        if (bond.lastTreasureGiftDay == dayKey) {
            return@withTransaction TreasureGiftResult.AlreadyGiftedToday
        }
        val treasure: TreasureItem = db.treasureDao().getTreasure(definition.emoji)
            ?: return@withTransaction TreasureGiftResult.TreasureUnavailable
        if (treasure.totalFound <= 0 || treasure.count <= 0) {
            return@withTransaction TreasureGiftResult.TreasureUnavailable
        }
        if (bond.bondPoints >= MAX_BOND && !acceptsNoBondReward) {
            return@withTransaction TreasureGiftResult.MaximumBondConfirmationRequired
        }
        val isFavorite: Boolean = definition.emoji in TreasureCatalog.getFavorites(getPersonality(petType))
        val requestedBondGain: Int = if (isFavorite) FAVORITE_GIFT_BOND_REWARD else GIFT_BOND_REWARD
        val nextBond: Int = (bond.bondPoints + requestedBondGain).coerceAtMost(MAX_BOND)
        val bondGained: Int = nextBond - bond.bondPoints.coerceAtMost(MAX_BOND)
        val remainingCount: Int = (treasure.count - 1).coerceAtLeast(0)
        db.treasureDao().updateTreasure(treasure.copy(count = remainingCount))
        db.petBondDao().upsert(
            bond.copy(
                bondPoints = nextBond,
                memoriesUnlocked = max(bond.memoriesUnlocked, memoryCountForBond(nextBond)),
                lastTreasureGiftDay = dayKey,
                treasuresGifted = bond.treasuresGifted + 1,
                favoriteTreasuresGifted = bond.favoriteTreasuresGifted + if (isFavorite) 1 else 0,
            )
        )
        TreasureGiftResult.Success(
            treasureId = definition.id,
            emoji = definition.emoji,
            isFavorite = isFavorite,
            bondGained = bondGained,
            remainingCount = remainingCount,
        )
    }

    suspend fun maybeAwardTreasureFromInteraction(petType: PetType): TreasureDiscoveryResult? {
        ensureWalletMigrated()
        return db.withTransaction {
            val petId: String = petIdOf(petType)
            if (db.companionDao().getExpedition()?.petId == petId) return@withTransaction null
            val bond: PetBondEntity = ensureBondEntity(petId)
            val interactionCount: Int = bond.bondPoints / INTERACTION_BOND_STEP
            val treasureCount: Int = getLifetimeTreasureCount()
            val regularMilestone: Int = interactionCount / INTERACTION_DISCOVERY_INTERVAL
            val advancesRegularMilestone: Boolean = regularMilestone > bond.lastTreasureInteractionMilestone
            // El primer tesoro es un extra temprano (3 interacciones) que NO consume el
            // hito regular de 12: así el segundo llega a las 12 (antes saltaba a las 24
            // porque el especial dejaba last=1). (L16)
            val isEarlyDiscovery: Boolean = treasureCount == 0 &&
                interactionCount >= FIRST_INTERACTION_DISCOVERY &&
                !advancesRegularMilestone
            if (!advancesRegularMilestone && !isEarlyDiscovery) return@withTransaction null
            if (advancesRegularMilestone) {
                db.petBondDao().upsert(bond.copy(lastTreasureInteractionMilestone = regularMilestone))
            }
            addTreasureInternal(petId, pickTreasureEmoji())
        }
    }

    suspend fun maybeAwardTreasureFromActiveMinute(petType: PetType): TreasureDiscoveryResult? {
        ensureWalletMigrated()
        return db.withTransaction {
            val petId: String = petIdOf(petType)
            if (db.companionDao().getExpedition()?.petId == petId) return@withTransaction null
            val bond: PetBondEntity = ensureBondEntity(petId)
            val treasureCount: Int = getLifetimeTreasureCount()
            val regularMilestone: Int = bond.activeMinutes / ACTIVE_MINUTE_DISCOVERY_INTERVAL
            val advancesRegularMilestone: Boolean = regularMilestone > bond.lastTreasureActiveMilestone
            // Primer tesoro al minuto 1 sin consumir el hito regular de 4 minutos. (L16)
            val isEarlyDiscovery: Boolean = treasureCount == 0 &&
                bond.activeMinutes >= FIRST_ACTIVE_MINUTE_DISCOVERY &&
                !advancesRegularMilestone
            if (!advancesRegularMilestone && !isEarlyDiscovery) return@withTransaction null
            if (advancesRegularMilestone) {
                db.petBondDao().upsert(bond.copy(lastTreasureActiveMilestone = regularMilestone))
            }
            addTreasureInternal(petId, pickTreasureEmoji())
        }
    }

    private suspend fun getLifetimeTreasureCount(): Int {
        val catalogEmoji: Set<String> = TreasureCatalog.all.map { definition -> definition.emoji }.toSet()
        return db.treasureDao().getAllTreasuresSnapshot()
            .filter { item -> item.emoji in catalogEmoji }
            .sumOf { item -> item.totalFound }
    }

    private suspend fun pickTreasureEmoji(): String {
        val allTreasures: List<String> = TreasureCatalog.all.map { definition -> definition.emoji }
        val found: Map<String, Int> = db.treasureDao().getAllTreasuresSnapshot()
            .associate { item -> item.emoji to item.totalFound }
        val unseen: List<String> = allTreasures.filter { emoji -> (found[emoji] ?: 0) == 0 }
        if (unseen.isNotEmpty()) return unseen.random()
        val minimumFound: Int = allTreasures.minOf { emoji -> found[emoji] ?: 0 }
        return allTreasures.filter { emoji -> (found[emoji] ?: 0) == minimumFound }.random()
    }

    private suspend fun addTreasureInternal(petId: String, emoji: String): TreasureDiscoveryResult {
        val now: Long = timeProvider.getCurrentTimeMillis()
        val existing: TreasureItem? = db.treasureDao().getTreasure(emoji)
        val isNewDiscovery: Boolean = existing == null || existing.totalFound <= 0
        val updatedTreasure: TreasureItem = existing?.copy(
            count = existing.count + 1,
            lastFoundAt = now,
            totalFound = existing.totalFound + 1,
        ) ?: TreasureItem(
            emoji = emoji,
            count = 1,
            firstFoundAt = now,
            lastFoundAt = now,
            totalFound = 1,
        )
        if (existing == null) {
            db.treasureDao().insertTreasure(updatedTreasure)
        } else {
            db.treasureDao().updateTreasure(updatedTreasure)
        }
        val bond: PetBondEntity = ensureBondEntity(petId)
        val nextBond: Int = (bond.bondPoints + if (isNewDiscovery) NEW_DISCOVERY_BOND_REWARD else 0)
            .coerceAtMost(MAX_BOND)
        db.petBondDao().upsert(
            bond.copy(
                bondPoints = nextBond,
                memoriesUnlocked = max(bond.memoriesUnlocked, memoryCountForBond(nextBond)),
            )
        )
        val wallet: PetBondEntity = ensureBondEntity(walletId)
        db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency + DISCOVERY_COIN_REWARD))
        val discoveredCount: Int = TreasureCatalog.all.count { definition ->
            val foundItem: TreasureItem? = db.treasureDao().getTreasure(definition.emoji)
            (foundItem?.totalFound ?: 0) > 0
        }
        val milestoneReward: MilestoneReward = reconcileTreasureMilestones(
            discoveredCount = discoveredCount,
            completionPetId = petId,
            completionTime = now,
        )
        if (isNewDiscovery) {
            // L11: un tesoro nuevo cuenta como evento raro presenciado en el progreso global.
            PetProgress(appContext).apply {
                trackRareEvent()
                flush()
            }
        }
        return TreasureDiscoveryResult(
            treasureId = requireNotNull(TreasureCatalog.getByEmoji(emoji)).id,
            emoji = emoji,
            isNewDiscovery = isNewDiscovery,
            coinsGained = DISCOVERY_COIN_REWARD + milestoneReward.coins,
            bondGained = nextBond - bond.bondPoints.coerceAtMost(MAX_BOND),
            milestone = milestoneReward.highestBadge,
        )
    }

    private suspend fun reconcileTreasureMilestones(
        discoveredCount: Int,
        completionPetId: String?,
        completionTime: Long,
    ): MilestoneReward {
        val stateDao = db.treasureCollectionStateDao()
        val state: TreasureCollectionStateEntity = stateDao.getState()
            ?: TreasureCollectionStateEntity()
        val rewards: List<TreasureBadge> = TreasureBadge.getRewardsAfter(
            state.lastRewardedMilestone,
            discoveredCount,
        )
        val rewardCoins: Int = rewards.sumOf { badge -> badge.rewardCoins }
        if (rewardCoins > 0) {
            val wallet: PetBondEntity = ensureBondEntity(walletId)
            db.petBondDao().upsert(wallet.copy(softCurrency = wallet.softCurrency + rewardCoins))
        }
        val hasCompleted: Boolean = discoveredCount >= TreasureCatalog.all.size
        val isNewCompletion: Boolean = hasCompleted && state.completedAt == 0L
        val nextState: TreasureCollectionStateEntity = state.copy(
            lastRewardedMilestone = rewards.lastOrNull()?.milestone ?: state.lastRewardedMilestone,
            completedAt = if (isNewCompletion) completionTime else state.completedAt,
            finalCollectorPetId = if (isNewCompletion) completionPetId.orEmpty() else state.finalCollectorPetId,
        )
        if (nextState != state || stateDao.getState() == null) stateDao.upsert(nextState)
        return MilestoneReward(rewards.lastOrNull(), rewardCoins)
    }

    private companion object {
        const val INTERACTION_REWARD_COOLDOWN_MS: Long = 60_000L
        const val CARE_BOND_REWARD: Int = 8
        const val MAX_BOND: Int = 100
        const val NEW_DISCOVERY_BOND_REWARD: Int = 1
        const val GIFT_BOND_REWARD: Int = 2
        const val FAVORITE_GIFT_BOND_REWARD: Int = 5
        const val DISCOVERY_COIN_REWARD: Int = 10
        const val INTERACTION_BOND_STEP: Int = 3
        /** Primer descubrimiento temprano (extra); no consume el hito regular de 12. */
        const val FIRST_INTERACTION_DISCOVERY: Int = 3
        const val INTERACTION_DISCOVERY_INTERVAL: Int = 12
        /** Primer descubrimiento temprano (extra); no consume el hito regular de 4. */
        const val FIRST_ACTIVE_MINUTE_DISCOVERY: Int = 1
        const val ACTIVE_MINUTE_DISCOVERY_INTERVAL: Int = 4
        const val KEY_DAILY_CLOCK_LAST_DAY: String = "daily_clock_last_day"
    }

    private data class MilestoneReward(
        val highestBadge: TreasureBadge?,
        val coins: Int,
    )
}
