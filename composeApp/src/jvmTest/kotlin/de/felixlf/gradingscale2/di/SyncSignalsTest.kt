package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import io.github.aakira.napier.Napier
import org.koin.core.Koin
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.context.stopKoin
import org.koin.core.instance.ResolutionContext
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The signals of the sync worker (#115) are in every build, so the start of the app must not create them. */
class SyncSignalsTest {
    @AfterTest
    fun tearDown() {
        stopKoin()
        Napier.takeLogarithm()
    }

    @OptIn(KoinInternalApi::class)
    private fun Koin.isCreated(type: KClass<*>): Boolean = instanceRegistry.instances.values
        .distinct()
        .single { type == it.beanDefinition.primaryType || type in it.beanDefinition.secondaryTypes }
        .isCreated(ResolutionContext(logger, scopeRegistry.rootScope, type))

    @Test
    fun theAppStart_createsNoneOfThem() {
        val koin = koinSetup().koin
        val signals = listOf(ConnectionReturns::class, AppVisibility::class, BackgroundTime::class)

        assertEquals(emptyList(), signals.filter { koin.isCreated(it) })

        koin.get<ConnectionReturns>()
        assertTrue(koin.isCreated(ConnectionReturns::class), "Or the check above sees nothing")
    }

    /** What the window tells one of them, the worker reads from the other. */
    @Test
    fun theWorkerAndTheWindow_shareOneVisibility() {
        val koin = koinSetup().koin

        assertSame<AppVisibility>(koin.get<AppVisibilityState>(), koin.get<AppVisibility>())
        assertTrue(koin.get<AppVisibility>().runsWhileHidden, "A desktop app goes on")
        koin.get<BackgroundTime>()
    }
}
