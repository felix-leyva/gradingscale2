package de.felixlf.gradingscale2.di

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import arrow.core.Some
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.account.AccountHost
import de.felixlf.gradingscale2.account.AccountSlots
import de.felixlf.gradingscale2.account.accountTripwires
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.usecases.GetCalculationSettingsUseCase
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCase
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.feature.sharing.api.BlockQuestionEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationMenuEntry
import de.felixlf.gradingscale2.feature.sharing.api.PersonReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.SharingRulesWindowEntry
import de.felixlf.gradingscale2.navigation.moderationSlotsFor
import de.felixlf.gradingscale2.navigation.rulesWindowFor
import de.felixlf.gradingscale2.settings.SettingsHost
import de.felixlf.gradingscale2.settings.rememberSettingsState
import de.felixlf.gradingscale2.synchost.SyncHost
import de.felixlf.gradingscale2.synchost.SyncOff
import de.felixlf.gradingscale2.synchost.SyncSetupOff
import de.felixlf.gradingscale2.synchost.SyncTripwires
import de.felixlf.gradingscale2.theme.AppTheme
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.koin.core.Koin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * A build nobody asked anything of has no accounts, sync or sharing (#225). If one of these fails because you added such
 * a feature: put its entry point behind [AccountFeatures], test it with the switch off, then update the check here.
 * They fail in a run with the switch on. The account screens are in the app, but only [AccountHost] may offer them;
 * `AccountEntryPointsTest` looks at every tab. Sharing screens are tested where they are: without [SharingAvailability]
 * they show nothing. The sync engine is in the app, but only `SyncModule` may use it, and it makes the sync service and the
 * first sign-in only with the switch on. A direct call from the app to [AccountService] is not caught. What is created at the
 * start is seen by [SyncSignalsTest] only: the tripwires load after `koinSetup()`.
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

        setContent {
            AccountHost(
                leaveScreens = {},
                closeScreens = {},
                onOpenRubric = {},
                onOpenClass = {},
                onCloseSettings = {},
                isSettingsOpen = false,
            ) { handedOver += it }
        }
        waitForIdle()

        assertEquals(listOf<AccountSlots?>(null), handedOver.distinct())
    }

    /**
     * The settings are in every build (#396), so their window must not reach for an account or for sync. It rightly reads the
     * settings (#397), which lie in the store that the tripwires guard, so only here the use cases answer without it.
     */
    @Test
    fun aDefaultBuildOpensTheSettings_andTouchesNothingOfAccountsOrSync() = runComposeUiTest {
        val tripwires = SyncTripwires()
        val settings = module {
            single { GetCalculationSettingsUseCase { flowOf(CalculationSettings()) } }
            single { SetChosenGradePercentageUseCase { Some(Unit) } }
            single { SetShownDecimalsUseCase { Some(Unit) } }
        }
        koinSetup().koin.loadModules(listOf(accountTripwires, tripwires.module, settings))
        lateinit var openSettings: () -> Unit

        setContent {
            val state = rememberSettingsState().also { openSettings = it.open }
            AppTheme {
                AccountHost(
                    leaveScreens = {},
                    closeScreens = {},
                    onOpenRubric = {},
                    onOpenClass = {},
                    onCloseSettings = state.close,
                    isSettingsOpen = state.isOpen,
                ) { account -> SettingsHost(state, accountRow = account?.settingsRow) }
            }
        }
        runOnIdle { openSettings() }
        waitForIdle()

        onNodeWithText("Version ${BuildConfigs.VERSION_NAME}").assertExists()
        onNodeWithText("Account and sync").assertDoesNotExist()
        assertEquals(emptySet(), tripwires.touched)
    }

    /** The Import tab gets no sharing rules (#298), so it has no link to them, and their window is not created. */
    @Test
    fun aDefaultBuildGivesTheImportTabNoSharingRules() = runComposeUiTest {
        var isResolved = false
        koinSetup().koin.loadModules(
            listOf(
                module {
                    single<SharingRulesWindowEntry> {
                        isResolved = true
                        SharingRulesWindowEntry { _, _, _ -> }
                    }
                },
            ),
        )
        val handedOver = mutableListOf<Boolean>()

        setContent { handedOver += rulesWindowFor() == null }
        waitForIdle()

        assertEquals(listOf(true), handedOver.distinct())
        assertFalse(isResolved)
    }

    /** Nor does it get anything to report, hide or block with (#298), and none of the windows is created. */
    @Test
    fun aDefaultBuildGivesTheImportTabNothingToReportOrBlock() = runComposeUiTest {
        val resolved = mutableListOf<String>()
        koinSetup().koin.loadModules(
            listOf(
                module {
                    single<ReportWindowEntry> { ReportWindowEntry { _, _, _ -> }.also { resolved += "report" } }
                    single<ModerationMenuEntry> { ModerationMenuEntry { _, _, _, _, _, _, _ -> }.also { resolved += "menu" } }
                    single<PersonReportWindowEntry> { PersonReportWindowEntry { _, _ -> }.also { resolved += "person" } }
                    single<BlockQuestionEntry> { BlockQuestionEntry { _, _, _ -> }.also { resolved += "block" } }
                },
            ),
        )
        val handedOver = mutableListOf<Boolean>()

        setContent { handedOver += moderationSlotsFor() == null }
        waitForIdle()

        assertEquals(listOf(true), handedOver.distinct())
        assertEquals(emptyList(), resolved.toList())
    }

    /**
     * The server of the tripwires has an address, so the switch alone keeps sync off, also in a build without one. Nor does it
     * read what this device is called (`OwnDevice`) or make an id of this installation (`InstallationId`, #117). Only here
     * nothing overrides the switch: this is what a release does.
     */
    @Test
    fun aDefaultBuildGetsNoSyncEngine() = runComposeUiTest {
        val tripwires = SyncTripwires()
        val koin = koinSetup().koin.apply { loadModules(listOf(tripwires.module)) }

        val sync = koin.get<SyncService>()
        setContent { SyncHost() }
        waitForIdle()
        sync.syncNow()

        assertSame<SyncService>(SyncOff, sync)
        assertEquals(SyncStatus(SyncPhase.Off, waitingChanges = 0), sync.status.value)
        assertEquals(emptySet(), tripwires.touched)
    }

    /** Without an owner of the data nothing syncs, so a release must not have what gives it one (#116). */
    @Test
    fun aDefaultBuildGetsNoFirstSignIn() = runTest {
        val tripwires = SyncTripwires()
        val koin = koinSetup().koin.apply { loadModules(listOf(tripwires.module)) }
        val nothing = DataCounts(rubrics = 0, classes = 0, students = 0, evaluations = 0, ownScales = 0)
        val both = SyncSetupQuestion.BothHaveData("uid", nothing, nothing, lastDevice = null, lastChange = null)
        val other = SyncSetupQuestion.DataOfOtherAccount("other", "uid", ownerEmail = null, signedInEmail = null, unsentChanges = 0)

        val setup = koin.get<SyncSetup>()
        setup.start()
        setup.retry()
        val answers = listOf(
            setup.combine(both),
            setup.useAccountData(both),
            setup.replaceOtherData(other),
            setup.acceptTerms(SyncSetupQuestion.AcceptTerms("uid")),
        )

        assertSame<SyncSetup>(SyncSetupOff, setup)
        assertEquals(List(4) { SyncSetupAnswer.NotNow }, answers)
        assertEquals<SyncSetupState>(SyncSetupState.Off, setup.state.value)
        assertEquals(emptySet(), tripwires.touched)
    }

    /** The rubric screens ask for the sync word in every build: it must be silent without reading anything of sync. */
    @Test
    fun aDefaultBuildSaysNoSyncWord_andReadsNoNotices() = runTest {
        val tripwires = SyncTripwires()
        val koin = koinSetup().koin.apply { loadModules(listOf(tripwires.module, accountTripwires)) }

        val word = koin.get<GetSyncWordUseCase>()().first()

        assertEquals<SyncWord>(SyncWord.Unsaid, word)
        assertEquals(emptySet(), tripwires.touched)
    }

    /** Or the tests above could pass because they look at the wrong things. Nothing is started: the parts only fail. */
    @Test
    fun withTheSwitchOn_theSameAppCreatesEveryPartOfSync() {
        val tripwires = SyncTripwires()
        val koin = switchedOnApp(tripwires)

        assertNotSame<SyncService>(SyncOff, koin.get<SyncService>())
        assertNotSame<SyncSetup>(SyncSetupOff, koin.get<SyncSetup>())

        val parts = setOf(
            AccountService::class,
            AccountDeletionDao::class,
            LocalDataDao::class,
            SyncStore::class,
            SyncFeed::class,
            SyncServer::class,
            ConnectionReturns::class,
            AppVisibility::class,
            BackgroundTime::class,
            OwnDevice::class,
            InstallationId::class,
            RubricArrivalReport::class,
            GradeScaleGenerator::class,
            PreferencesDao::class,
        )
        assertEquals<Set<KClass<*>>>(parts, tripwires.touched)
    }

    @Test
    fun withTheSwitchOnButNoServer_thereIsNoSync() {
        val tripwires = SyncTripwires(isServerConfigured = false)
        val koin = switchedOnApp(tripwires)

        assertSame<SyncService>(SyncOff, koin.get<SyncService>())
        assertSame<SyncSetup>(SyncSetupOff, koin.get<SyncSetup>())
        assertEquals<Set<KClass<*>>>(setOf(SyncServer::class), tripwires.touched)
    }

    private fun switchedOnApp(tripwires: SyncTripwires): Koin = koinSetup().koin.apply {
        loadModules(listOf(tripwires.module, module { single { AccountFeatures(isEnabled = true) } }))
    }

    /**
     * Who uses the engine past `SyncModule` is past the switch. Looks for the package anywhere in a file, so an import with a
     * wildcard, a full name in the code and a file that claims to be in the package are found too.
     */
    @Test
    fun onlyTheSyncModuleUsesTheEngine() {
        val engine = Regex("""\bde\.felixlf\.gradingscale2\.sync\b""")
        val folders = listOf("src", "../androidApp/src", "../feature", "../core", "../data").map(::File)
        val sources = folders.associateWith { it.productionSources() }

        assertEquals(emptyList(), sources.filterValues { it.isEmpty() }.keys.toList(), "Not the folders of the app")
        val users = sources.values.flatten().filter { engine.containsMatchIn(it.readText()) }.map { it.name }
        assertEquals(listOf("SyncModule.kt"), users)
    }

    private fun File.productionSources(): List<File> = walkTopDown()
        .onEnter { it.name != "build" && !it.name.endsWith("Test") && !it.endsWith("core/sync") }
        .filter { it.extension == "kt" }
        .toList()
}
