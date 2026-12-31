package com.pixelpals.app.feature.rewards

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** A hint about connectivity only. Consent, inventory and the daily limit are separate checks. */
internal fun rewardNetwork(context: Context): Flow<Boolean> = callbackFlow {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    // The default callback receives capabilities for the current network on API 26+.
    // Stay unavailable until that first notification, including when there is no network.
    trySend(false)
    if (manager == null) {
        close()
        return@callbackFlow
    }
    val observer = object : ConnectivityManager.NetworkCallback() {
        private var current: Network? = null

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            current = network
            trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))
        }

        override fun onLost(network: Network) {
            if (current != network) return
            current = null
            trySend(false)
        }
    }
    try {
        manager.registerDefaultNetworkCallback(observer)
    } catch (_: RuntimeException) {
        // A denied query or exhausted callback budget must never prevent normal care.
        close()
        return@callbackFlow
    }
    awaitClose { manager.unregisterNetworkCallback(observer) }
}.distinctUntilChanged()
