package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.network.connection.NetworkReturns
import de.felixlf.gradingscale2.network.connection.browserNetwork
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideConnectionReturns(): ConnectionReturns = NetworkReturns(browserNetwork())

internal actual fun connectionPlatformModule(): Module = module {
    single { create(::provideConnectionReturns) }
}
