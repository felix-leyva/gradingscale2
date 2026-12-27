package de.felixlf.gradingscale2.network.connection

import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * The common half of every platform. [hasNetwork] begins with the present state, which is news to nobody, and must be cold:
 * the app listens to the system only while somebody collects [signals].
 */
internal class NetworkReturns(private val hasNetwork: Flow<Boolean>) : ConnectionReturns {
    override fun signals(): Flow<Unit> = hasNetwork
        .distinctUntilChanged()
        .drop(1)
        .filter { isConnected -> isConnected }
        .map { }
        .catch { failure -> Napier.w { "No signals of the network: ${failure::class.simpleName}" } }
}
