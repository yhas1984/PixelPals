package com.pixelpals.app.core.visuals

import android.graphics.Bitmap
import com.pixelpals.app.core.stage.PetStage
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/** Shared motion atlases. Only the decode path takes the cache lock, never UI teardown. */
internal class MotionSheetCache {
    private class Sheet(bitmap: Bitmap) {
        val pixels = WeakReference(bitmap)
        var users = 0
        var borrowed = false

        @Synchronized
        fun acquire(owner: Use?): Bitmap? {
            val bitmap = pixels.get()?.takeUnless { it.isRecycled } ?: return null
            if (owner == null) {
                // A fitting preview, portrait or scheduled rest may outlive both hosts.
                borrowed = true
            } else {
                owner.register { release() }
                users++
            }
            return bitmap
        }

        @Synchronized
        private fun release() {
            users--
            if (users == 0 && !borrowed) pixels.get()?.recycle()
        }
    }

    /** A view can use a motion bank plus additional home-only turns and rest poses. */
    class Use : AutoCloseable {
        private var releases: MutableList<() -> Unit>? = mutableListOf()

        @Synchronized
        internal fun register(callback: () -> Unit) {
            checkNotNull(releases).add(callback)
        }

        override fun close() {
            val callbacks = synchronized(this) { releases.also { releases = null } }
            callbacks?.forEach { it() }
        }
    }

    /**
     * Readers for sliced packs already serialize decoding and cache the assembled art.
     * Reserve the bank before consulting those weak caches, so closing the last view
     * cannot recycle a cell while a preview or a new host is assembling its frames.
     */
    class Cells {
        private val stages = PetStage.entries.associateWith { Bank() }

        fun <T> read(stage: PetStage, owner: Use?, pixels: (T) -> List<Bitmap>, load: () -> T): T {
            val bank = stages.getValue(stage)
            bank.enter()
            var transferred = false
            try {
                val value = load()
                bank.record(pixels(value), borrowed = owner == null)
                if (owner != null) {
                    owner.register(bank::leave)
                    transferred = true
                }
                return value
            } finally {
                if (!transferred) bank.leave()
            }
        }

        private class Bank {
            private var users = 0
            // Aliased frames have one entry. A fitting room may borrow just a subset.
            private val cells = WeakHashMap<Bitmap, Boolean>()

            @Synchronized
            fun enter() { users++ }

            @Synchronized
            fun record(images: List<Bitmap>, borrowed: Boolean) {
                for (bitmap in images) {
                    check(!bitmap.isRecycled)
                    if (borrowed || bitmap !in cells) cells[bitmap] = borrowed
                }
            }

            @Synchronized
            fun leave() {
                if (--users != 0) return
                val iterator = cells.entries.iterator()
                while (iterator.hasNext()) {
                    val entry = iterator.next()
                    if (!entry.value) {
                        entry.key.recycle()
                        iterator.remove()
                    }
                }
            }
        }
    }

    @Synchronized
    fun clear() { entries.clear() }

    private val entries = mutableMapOf<String, Sheet>()

    @Synchronized
    fun obtain(key: String, owner: Use?, prefer: String? = null, decode: () -> Bitmap): Bitmap {
        if (prefer != null) entries[prefer]?.acquire(owner)?.let { return it }
        entries[key]?.acquire(owner)?.let { return it }
        val bitmap = decode()
        val sheet = Sheet(bitmap)
        check(sheet.acquire(owner) === bitmap)
        entries[key] = sheet
        return bitmap
    }
}
