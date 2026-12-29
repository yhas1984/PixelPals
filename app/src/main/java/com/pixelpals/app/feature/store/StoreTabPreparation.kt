package com.pixelpals.app.feature.store

import android.os.Looper
import android.os.MessageQueue
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.pixelpals.app.R
import com.pixelpals.app.databinding.FragmentStoreCoinsBinding
import com.pixelpals.app.feature.home.StoreDecorationAdapter
import com.pixelpals.app.feature.home.StoreRoomResources
import com.pixelpals.app.navigation.StoreSection
import kotlin.coroutines.resume
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine

/** Unbound views for the first visit only. No offscreen fragments, image loads or ad requests. */
internal class StoreTabPreparation {
    private var coins: FragmentStoreCoinsBinding? = null
    private var rewards: RewardPanel? = null
    private var coinsVisited = false

    fun takeCoins(): FragmentStoreCoinsBinding? {
        coinsVisited = true
        return coins.also { coins = null }
    }

    fun takeRewards(): RewardPanel? = rewards.also { rewards = null }

    suspend fun prepare(store: StoreFragment, pager: ViewPager2, room: StoreRoomResources) = coroutineScope {
        val parent = pager.getChildAt(0) as? RecyclerView ?: return@coroutineScope
        // Use the same holder factory as the catalogue. The visible adapter installs all actions on bind.
        val factory = StoreDecorationAdapter(this, room) { _, _ -> }
        delay(120)
        for (step in 0..4) {
            waitForIdle()
            if (!store.isResumed || !pager.isShown || pager.currentItem != StoreSection.COSMETICS.pageIndex ||
                pager.scrollState != ViewPager2.SCROLL_STATE_IDLE || coinsVisited ||
                pager.findViewById<RecyclerView>(R.id.storeList)?.scrollState != RecyclerView.SCROLL_STATE_IDLE) break
            when (step) {
                0 -> room.cards.putRecycledView(factory.createViewHolder(parent, R.layout.item_store_room))
                1 -> coins = FragmentStoreCoinsBinding.inflate(store.layoutInflater)
                2 -> rewards = RewardPanel(store)
                else -> room.cards.putRecycledView(factory.createViewHolder(parent, R.layout.item_store_decor))
            }
            delay(24)
        }
    }

    // Let pending input and layout work run before each individual inflation.
    private suspend fun waitForIdle() = suspendCancellableCoroutine { continuation ->
        val queue = Looper.myQueue()
        val handler = MessageQueue.IdleHandler {
            continuation.resume(Unit)
            false
        }
        queue.addIdleHandler(handler)
        continuation.invokeOnCancellation { queue.removeIdleHandler(handler) }
    }
}
