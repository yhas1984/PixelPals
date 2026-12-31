package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.view.doOnLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.databinding.ItemStoreDecorBinding
import com.pixelpals.app.databinding.ItemStoreRoomBinding
import com.pixelpals.app.feature.store.coinQuantity
import com.pixelpals.app.feature.store.showCoinIcon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val DecorationKind.storeLabel: Int
    get() = when (this) {
        DecorationKind.BED -> R.string.decoration_beds
        DecorationKind.TOY -> R.string.decoration_toys
        DecorationKind.BOWL -> R.string.decoration_food
        DecorationKind.PLANT -> R.string.decoration_plants
        DecorationKind.DISPLAY -> R.string.decoration_display
        DecorationKind.LAMP -> R.string.decoration_lights
    }

internal data class StoreDecoration(
    val item: Decoration,
    val room: StoreRoomArt,
    val owned: Boolean,
    val placed: Boolean,
    val featured: Boolean,
    val group: Boolean,
) {
    val forSale: Boolean get() = !owned && item.expedition == null && item.price > 0

    fun status(context: Context): String {
        val expedition = item.expedition?.let(ExpeditionDestination::find)
        return when {
            placed -> context.getString(R.string.decoration_in_use)
            item in DecorationCatalog.starters -> context.getString(R.string.decoration_included)
            owned -> context.getString(R.string.home_owned)
            expedition != null -> context.getString(R.string.decoration_reward, context.getString(expedition.title))
            else -> context.coinQuantity(item.price)
        }
    }

    companion object {
        fun rows(world: CompanionWorld, room: StoreRoomArt, filter: DecorationKind?): List<StoreDecoration> {
            val owned = world.inventory.mapTo(hashSetOf()) { it.decorationId }
            val placed = world.placements.filter { it.petId == room.pet.name.lowercase() }
                .mapTo(hashSetOf()) { it.decorationId }
            val items = DecorationCatalog.all.filter { filter == null || it.kind == filter }
            // Only the featured row draws the room. A new portrait must not rebind every thumbnail.
            val thumbnail = room.copy(portrait = null, backdrop = null, loading = false)
            return items.mapIndexed { index, item ->
                StoreDecoration(item, if (index == 0) room else thumbnail,
                    item.id in owned || item.id in placed || item in DecorationCatalog.starters,
                    item.id in placed, index == 0, filter == null && index > 0 && items[index - 1].kind != item.kind)
            }
        }
    }
}

internal fun interface DecorationSprites {
    suspend fun sprite(pet: PetType, id: String): Bitmap?
}

/** Scoped to one visit to the store. A swipe back can reuse the same uploaded textures. */
internal class StoreRoomResources(context: Context, private val scope: CoroutineScope) : DecorationSprites {
    private val app = context.applicationContext
    val cards = RecyclerView.RecycledViewPool().apply {
        setMaxRecycledViews(R.layout.item_store_room, 1)
        setMaxRecycledViews(R.layout.item_store_decor, 8)
    }
    // At most one catalogue of 24 original 192px sprites. With seven slots, a round trip
    // uploaded the same textures repeatedly, even after the software copies were evicted.
    val thumbnails = object : LruCache<Pair<PetType, String>, Bitmap>(24 * 192 * 192 * 4) {
        override fun sizeOf(key: Pair<PetType, String>, value: Bitmap): Int = value.allocationByteCount
    }
    private val loading = mutableMapOf<Pair<PetType, String>, Deferred<Bitmap?>>()
    private var background: Pair<PetType, Deferred<Bitmap?>>? = null
    private val prices = mutableMapOf<Int, String>()

    fun status(context: Context, row: StoreDecoration): String =
        if (row.forSale) prices.getOrPut(row.item.price) { row.status(context) } else row.status(context)

    // The card, adjacent row and dialog can all request the same image. Only the view
    // of the store owns the decode. Recycling a card only cancels its own subscription.
    private fun request(key: Pair<PetType, String>): Deferred<Bitmap?> {
        loading[key]?.let { return it }
        val job = scope.async(start = CoroutineStart.LAZY) {
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    Home3dArtwork.loadPreview(app, key.first, key.second)?.also { it.prepareToDraw() }
                }
                if (bitmap != null) thumbnails.put(key, bitmap)
                bitmap
            } finally {
                loading.remove(key)
            }
        }
        loading[key] = job
        job.start()
        return job
    }

    fun prefetch(row: StoreDecoration) {
        val key = row.room.pet to row.item.id
        if (thumbnails.get(key) == null) request(key)
    }

    override suspend fun sprite(pet: PetType, id: String): Bitmap? {
        val key = pet to id
        return thumbnails.get(key) ?: request(key).await()
    }

    /** Start the visible part of the unfiltered catalogue before the page is laid out. */
    fun prepareRoom(pet: PetType) {
        backgroundFor(pet)
        for (item in DecorationCatalog.all.take(3)) {
            val key = pet to item.id
            if (thumbnails.get(key) == null) request(key)
        }
    }

    private fun backgroundFor(pet: PetType): Deferred<Bitmap?> {
        background?.takeIf { it.first == pet }?.let { return it.second }
        return scope.async(Dispatchers.IO) {
            Home3dArtwork.storeBackdrop(app, pet)?.also { it.prepareToDraw() }
        }.also { background = pet to it }
    }

    suspend fun backdrop(pet: PetType): Bitmap? {
        val job = backgroundFor(pet)
        val result = job.await()
        if (result == null && background?.second === job) background = null
        return result
    }
}

internal class StoreDecorationAdapter(
    private val scope: CoroutineScope,
    private val images: StoreRoomResources,
    private val preview: (Decoration, Boolean) -> Unit,
) : ListAdapter<StoreDecoration, StoreDecorationAdapter.Holder>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<StoreDecoration>() {
            override fun areItemsTheSame(old: StoreDecoration, new: StoreDecoration): Boolean = old.item.id == new.item.id
            override fun areContentsTheSame(old: StoreDecoration, new: StoreDecoration): Boolean = old == new
        }
    }

    // Keep the room in one dedicated holder. A thumbnail never needs a second scene or its labels.
    override fun getItemViewType(position: Int): Int = if (getItem(position).featured) R.layout.item_store_room
        else R.layout.item_store_decor

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val views = ItemStoreDecorBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        val hero = if (viewType == R.layout.item_store_room) ItemStoreRoomBinding.bind(views.decorHeroStub.inflate()) else null
        return Holder(views, hero)
    }

    private var preparingCard = false

    // Keep one spare compact card ahead of the visible rows. Split inflation and
    // binding across frames without constructing the entire catalogue on entry.
    override fun onViewAttachedToWindow(holder: Holder) {
        if (preparingCard || holder.bindingAdapterPosition !in 0 until itemCount - 1) return
        val list = holder.itemView.parent as? RecyclerView ?: return
        val type = R.layout.item_store_decor
        val pool = list.recycledViewPool
        if (pool.getRecycledViewCount(type) > 0) return
        preparingCard = true
        list.postOnAnimation {
            preparingCard = false
            if (list.adapter !== this || !list.isAttachedToWindow ||
                !list.canScrollVertically(1) || pool.getRecycledViewCount(type) > 0) return@postOnAnimation
            pool.putRecycledView(createViewHolder(list, type))
        }
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position), scope, images, preview)
        // The next row is usually needed before the next IO dispatch. Never warm a whole list.
        currentList.getOrNull(position + 1)?.let(images::prefetch)
    }
    override fun onViewRecycled(holder: Holder) = holder.recycle()

    class Holder(
        private val views: ItemStoreDecorBinding,
        private val hero: ItemStoreRoomBinding?,
    ) : RecyclerView.ViewHolder(views.root) {
        private val target = hero?.decorScene ?: views.decorThumb
        private var job: Job? = null

        init {
            views.decorThumb.isVisible = hero == null
            views.decorChevron.isVisible = hero == null
            views.decorTry.isVisible = hero != null
            if (hero != null) {
                val context = views.root.context
                views.decorTry.background = HomeUi.surface(context.getColor(R.color.brand_primary), HomeUi.dp(context, 22).toFloat())
            }
        }

        fun recycle() {
            job?.cancel()
            job = null
            views.decorCard.setOnClickListener(null)
            target.clearArtwork()
        }

        fun bind(row: StoreDecoration, scope: CoroutineScope, images: StoreRoomResources,
                 preview: (Decoration, Boolean) -> Unit) = with(views) {
            val context = root.context
            val room = row.room
            val title = DecorationPresentation.title(context, row.item, room.pet)
            val state = images.status(context, row)
            decorGroup.isVisible = row.group
            if (row.group) decorGroup.setText(row.item.kind.storeLabel)
            if (hero != null) with(hero) {
                val style = CompanionStyle(context, room.pet, room.stage)
                style.bindStage(decorRoomLabel)
                decorRoomLabel.text = context.getString(R.string.decoration_scene,
                    context.getString(room.pet.displayNameResId), context.getString(style.stageLabel))
                decorRoomLabel.doOnLayout { decorScene.labelBottom = it.bottom }
            }
            decorTitle.text = title
            decorStatus.text = state
            decorStatus.showCoinIcon(row.forSale)
            decorStatus.setTextColor(context.getColor(if (row.forSale) R.color.price_text else R.color.brand_primary))
            decorCard.contentDescription = context.getString(R.string.decoration_open, title, state)
            decorCard.setOnClickListener { preview(row.item, row.owned) }
            job?.cancel()
            val key = room.pet to row.item.id
            val cached = images.thumbnails.get(key)
            if (cached != null) {
                target.bind(room, row.item, cached, row.featured)
            } else {
                target.clearArtwork()
                job = scope.launch {
                    val bitmap = images.sprite(room.pet, row.item.id)
                    target.bind(room, row.item, bitmap, row.featured)
                }
            }
        }
    }
}
