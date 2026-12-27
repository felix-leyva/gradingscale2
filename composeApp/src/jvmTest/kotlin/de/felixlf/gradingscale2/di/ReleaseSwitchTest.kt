package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import io.github.aakira.napier.Napier
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A build nobody asked anything of has no accounts, sync or sharing (#225). If one of these fails because you added such
 * a feature: put its entry point behind [AccountFeatures], test it with the switch off, then update the check here.
 * Sharing screens are tested where they are: without [SharingAvailability] they show nothing.
 */
class ReleaseSwitchTest {
    @AfterTest
    fun tearDown() {
        stopKoin()
        Napier.takeLogarithm()
    }

    @Test
    fun theSwitchIsOff_andSoIsSharing() {
        koinSetup()

        assertFalse(KoinPlatform.getKoin().get<AccountFeatures>().isEnabled)
        assertFalse(KoinPlatform.getKoin().get<SharingAvailability>().isAvailable)
    }

    @Test
    fun noSyncTransportIsPartOfTheApp() {
        koinSetup()

        assertNull(KoinPlatform.getKoin().getOrNull<SyncTransport>())
    }

    @Test
    fun theAccountScreensAreNotPartOfTheApp() {
        val modules = System.getProperty("java.class.path").split(File.pathSeparator).map { it.replace('\\', '/') }

        // So that the check cannot pass because the class path looks different from what it expects.
        assertTrue(modules.any { "/feature/sharing/" in it })
        assertFalse(modules.any { "/feature/account/" in it })
    }
}
