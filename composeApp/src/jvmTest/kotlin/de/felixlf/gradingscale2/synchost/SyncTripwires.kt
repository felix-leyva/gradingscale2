package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import org.koin.core.module.Module
import org.koin.dsl.module
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

/**
 * Notes which part of sync was created, instead of failing there: the engine catches what its parts throw. The server says
 * that it is configured, whatever the address of this build is, so that only the release switch can keep sync off.
 */
internal class SyncTripwires(private val isServerConfigured: Boolean = true) {
    private val mutableTouched = ConcurrentHashMap.newKeySet<KClass<*>>()
    val touched: Set<KClass<*>> get() = mutableTouched.toSet()

    val module = module {
        tripwire<AccountService> { unusable() }
        tripwire<AccountDeletionDao> { unusable() }
        tripwire<LocalDataDao> { unusable() }
        tripwire<SyncStore> { unusable() }
        tripwire<SyncFeed> { unusable() }
        tripwire<SyncServer> { server }
        tripwire<ConnectionReturns> { unusable() }
        tripwire<AppVisibility> { unusable() }
        tripwire<BackgroundTime> { unusable() }
        tripwire<OwnDevice> { unusable() }
        tripwire<InstallationId> { unusable() }
        tripwire<RubricArrivalReport> { unusable() }
        tripwire<GradeScaleGenerator> { unusable() }
        tripwire<PreferencesDao> { unusable() }
        // A window asks for the class itself.
        tripwire<AppVisibilityState> { AppVisibilityState(runsWhileHidden = true) }
    }

    private val server = object : SyncServer {
        override val isConfigured = isServerConfigured

        override fun transport(uid: String, deviceId: String): SyncTransport {
            mutableTouched += SyncTransport::class
            error("A transport was made")
        }
    }

    private inline fun <reified T : Any> Module.tripwire(crossinline create: () -> T) {
        single<T> {
            mutableTouched += T::class
            create()
        }
    }

    private inline fun <reified T : Any> unusable(): T {
        val type = T::class.java
        return type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, call, _ -> error("$call was called") })
    }
}
