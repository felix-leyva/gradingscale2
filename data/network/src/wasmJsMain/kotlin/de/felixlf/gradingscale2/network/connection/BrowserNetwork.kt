@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.network.connection

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun browserNetwork(): Flow<Boolean> = callbackFlow {
    trySend(isOnline())
    val stopListening = listenToNetwork { isOnline -> trySend(isOnline) }
    awaitClose { stopListening() }
}

private fun isOnline(): Boolean = js("window.navigator.onLine")

/** The listeners stay on the side of JavaScript, because only the same function object can be removed again. */
private fun listenToNetwork(onChange: (Boolean) -> Unit): () -> Unit = js(
    """{
        const onOnline = () => onChange(true);
        const onOffline = () => onChange(false);
        window.addEventListener('online', onOnline);
        window.addEventListener('offline', onOffline);
        return () => {
            window.removeEventListener('online', onOnline);
            window.removeEventListener('offline', onOffline);
        };
    }""",
)
