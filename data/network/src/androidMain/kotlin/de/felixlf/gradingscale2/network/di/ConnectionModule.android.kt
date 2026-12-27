package de.felixlf.gradingscale2.network.di

import android.content.Context
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.network.connection.NetworkReturns
import de.felixlf.gradingscale2.network.connection.defaultNetwork
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideConnectionReturns(context: Context): ConnectionReturns = NetworkReturns(defaultNetwork(context))

internal actual fun connectionPlatformModule(): Module = module {
    single { create(::provideConnectionReturns) }
}
