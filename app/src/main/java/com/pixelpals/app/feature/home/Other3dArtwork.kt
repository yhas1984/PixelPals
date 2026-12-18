package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * DEBUG-ONLY raster art for phase 4: journal memories, dream clouds and selection portraits.
 * Every surface keeps its existing vector/2D painter as fallback when the debug flag is off
 * or when an asset is missing.
 */
internal object Other3dArtwork {
    private const val ROOT: String = "home3d"
    private val DREAM_FILES: List<String> = listOf(
        "dreams/dream_moon.webp",
        "dreams/dream_heart.webp",
        "dreams/dream_ball.webp",
    )
    private val executor = Executors.newFixedThreadPool(2)
    private val cache = ConcurrentHashMap<String, Bitmap>()
    private val waiters = ConcurrentHashMap<String, CopyOnWriteArrayList<(Bitmap?) -> Unit>>()
    private val queued = ConcurrentHashMap.newKeySet<String>()

    fun enabled(): Boolean = BuildConfig.DEBUG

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
        cache[path]?.let { bitmap ->
            onLoaded?.invoke(bitmap)
            return
        }
        if (onLoaded != null) {
            waiters.computeIfAbsent(path) { CopyOnWriteArrayList() }.add(onLoaded)
        }
        if (!queued.add(path)) return
        val appContext: Context = context.applicationContext
        executor.execute {
            val bitmap: Bitmap? = decode(appContext, path)
            if (bitmap != null) cache[path] = bitmap
            queued.remove(path)
            waiters.remove(path)?.forEach { listener -> listener(bitmap) }
        }
    }

    fun preloadDreams(context: Context) {
        if (!enabled()) return
        DREAM_FILES.forEach { path -> load(context, path) }
    }

    fun dreamCloud(index: Int): Bitmap? {
        if (!enabled()) return null
        return cache[dreamPath(index)]
    }

    /** Small synchronous cache hit for card binds; the first decode warms the cache. */
    fun portrait(context: Context, pet: PetType?): Bitmap? {
        if (!enabled() || pet == null) return null
        val path: String = portraitPath(pet) ?: return null
        cache[path]?.let { return it }
        val bitmap: Bitmap = decode(context.applicationContext, path) ?: return null
        cache[path] = bitmap
        return bitmap
    }

    /** Synchronous loader for deterministic tests and explicit preloads. */
    fun loadNow(context: Context, path: String): Bitmap? {
        if (!enabled()) return null
        cache[path]?.let { return it }
        return decode(context.applicationContext, path)?.also { cache[path] = it }
    }

    private fun decode(context: Context, path: String): Bitmap? = try {
        context.assets.open(ROOT + "/" + path).use { stream ->
            val options: BitmapFactory.Options = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeStream(stream, null, options)
        }
    } catch (_: Exception) { null }
}
