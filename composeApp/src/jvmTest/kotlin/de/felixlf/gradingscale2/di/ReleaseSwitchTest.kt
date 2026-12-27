package de.felixlf.gradingscale2.di

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.account.AccountHost
import de.felixlf.gradingscale2.account.AccountSlots
import de.felixlf.gradingscale2.account.accountTripwires
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import io.github.aakira.napier.Napier
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A build nobody asked anything of has no accounts, sync or sharing (#225). If one of these fails because you added such
 * a feature: put its entry point behind [AccountFeatures], test it with the switch off, then update the check here.
 * They fail in a run with the switch on. The account screens are in the app, but only [AccountHost] may offer them;
 * `AccountEntryPointsTest` looks at every tab. Sharing screens are tested where they are: without [SharingAvailability]
 * they show nothing. A direct call from the app to [de.felixlf.gradingscale2.entities.network.AccountService] is not caught, and
 * neither is an `AccountService` created at start: the tripwires load after `koinSetup()`.
 */
@OptIn(ExperimentalTestApi::class)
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
    fun aDefaultBuildOffersNoAccountEntries_andCreatesNoAccountService() = runComposeUiTest {
        koinSetup().koin.loadModules(listOf(accountTripwires))
        val handedOver = mutableListOf<AccountSlots?>()

        setContent { AccountHost(leaveScreens = {}) { handedOver += it } }
        waitForIdle()

        assertEquals(listOf<AccountSlots?>(null), handedOver.distinct())
    }

    @Test
    fun theSyncEngineIsNotPartOfTheApp() {
        val modules = System.getProperty("java.class.path").split(File.pathSeparator).map { it.replace('\\', '/') }

        // So that the check cannot pass because the class path looks different from what it expects.
        assertTrue(modules.any { "/feature/account/" in it })
        assertFalse(modules.any { "/core/sync/" in it })
    }
}
