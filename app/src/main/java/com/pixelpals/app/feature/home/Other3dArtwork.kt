package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.pixelpals.app.core.domain.PetType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Raster art for phase 4: journal memories, dream clouds and selection portraits.
 * Every surface keeps its existing vector/2D painter as fallback when an asset is missing.
 */
internal object Other3dArtwork {
    private const val ROOT: String = "home3d"
    private val DREAM_FILES: List<String> = listOf(
        "dreams/dream_moon.webp",
        "dreams/dream_heart.webp",
        "dreams/dream_ball.webp",
    )
    private val executor = Executors.newFixedThreadPool(2)
    // Dream clouds must remain available to the overlay even after Home is hidden.
    private val dreams = ConcurrentHashMap<String, Bitmap>()
    private const val CACHE_BYTES = 3 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val waiters = mutableMapOf<String, MutableList<(Bitmap?) -> Unit>>()
    private var generation = 0

    fun trimMemory() = synchronized(waiters) {
        generation++
        cache.evictAll()
    }

    private fun cached(path: String): Bitmap? = dreams[path] ?: cache.get(path)

    private fun remember(path: String, bitmap: Bitmap, ticket: Int) {
        if (path in DREAM_FILES) dreams[path] = bitmap
        else if (ticket == generation) cache.put(path, bitmap)
    }

    fun enabled(): Boolean = true

    /** Forest/night/meadow expedition memories, care and bond; object keeps the vector illustration. */
    fun memoryPath(kind: String, detail: String): String? = when {
        kind == "expedition" && detail == "forest" -> "memories/forest.webp"
        kind == "expedition" && detail == "night" -> "memories/night.webp"
        kind == "expedition" && detail == "meadow" -> "memories/meadow.webp"
        kind == "care" -> "memories/care.webp"
        kind == "bond" || kind == "adopt" -> "memories/bond.webp"
        else -> null
    }

    fun portraitPath(pet: PetType?): String? = pet?.let { "portraits/" + it.name.lowercase() + ".webp" }

    fun dreamPath(index: Int): String = DREAM_FILES[index.coerceIn(0, DREAM_FILES.lastIndex)]

    /** Loads off the main thread; every waiter is notified once, including on a miss. */
    fun load(context: Context, path: String, onLoaded: ((Bitmap?) -> Unit)? = null) {
        if (!enabled()) {
            onLoaded?.invoke(null)
            return
        }
        val ticket: Int
        val ready: Bitmap?
        synchronized(waiters) {
            ready = cached(path)
            if (ready == null) {
                val pending = waiters[path]
                val callbacks = pending ?: mutableListOf<(Bitmap?) -> Unit>().also { waiters[path] = it }
                if (onLoaded != null) callbacks.add(onLoaded)
                if (pending != null) return
            }
            ticket = generation
        }
        if (ready != null) {
            onLoaded?.invoke(ready)
            return
        }
        val appContext: Context = context.applicationContext
        executor.execute {
            val bitmap = cached(path) ?: decode(appContext, path)
            val callbacks = synchronized(waiters) {
                if (bitmap != null) remember(path, bitmap, ticket)
                waiters.remove(path)
            }
            callbacks?.forEach { listener -> listener(bitmap) }
        }
    }

    fun preloadDreams(context: Context) {
        if (!enabled()) return
        DREAM_FILES.forEach { path -> load(context, path) }
    }

    fun dreamCloud(index: Int): Bitmap? {
        if (!enabled()) return null
        return dreams[dreamPath(index)]
    }

    /** Small synchronous cache hit for card binds; the first decode warms the cache. */
    fun portrait(context: Context, pet: PetType?): Bitmap? {
        if (!enabled() || pet == null) return null
        val path: String = portraitPath(pet) ?: return null
        return loadNow(context, path)
    }

    /** Synchronous loader for deterministic tests and explicit preloads. */
    fun loadNow(context: Context, path: String): Bitmap? {
        if (!enabled()) return null
        val ticket = synchronized(waiters) {
            cached(path)?.let { return it }
            generation
        }
        val bitmap = decode(context.applicationContext, path) ?: return null
        return synchronized(waiters) {
            cached(path) ?: bitmap.also { remember(path, it, ticket) }
        }
    }

    private fun decode(context: Context, path: String): Bitmap? = try {
        context.assets.open(ROOT + "/" + path).use { stream ->
            val options: BitmapFactory.Options = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeStream(stream, null, options)
        }
    } catch (_: Exception) { null }
}
