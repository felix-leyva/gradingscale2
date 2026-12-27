package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.network.connection.NetworkReturns
import de.felixlf.gradingscale2.network.connection.hasNetworkAddress
import de.felixlf.gradingscale2.network.connection.watchedNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** Not the `io` of the app: that is one thread for the database, and Windows can take its time to list the interfaces. */
private fun provideConnectionReturns(): ConnectionReturns =
    NetworkReturns(watchedNetwork(::hasNetworkAddress).flowOn(Dispatchers.IO))

internal actual fun connectionPlatformModule(): Module = module {
    single { create(::provideConnectionReturns) }
}
