package de.felixlf.gradingscale2.network.connection

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Whether apps have a network to use. The callback alone does not say that there is none when it is registered, so the state
 * is asked for first. A change from Wi-Fi to mobile data is another [Network] without a loss in between, so not a return.
 * Needs `ACCESS_NETWORK_STATE`.
 */
internal fun defaultNetwork(context: Context): Flow<Boolean> = callbackFlow {
    val connectivity = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trySend(true)
        }

        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    trySend(connectivity.activeNetwork != null)
    connectivity.registerDefaultNetworkCallback(callback)
    awaitClose { connectivity.unregisterNetworkCallback(callback) }
}
