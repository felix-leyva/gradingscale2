package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.di.accountFeatureModule
import de.felixlf.gradingscale2.feature.account.di.deletionFakesModule
import de.felixlf.gradingscale2.feature.account.di.syncFakesModule
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The path the app takes: entry from Koin, which creates the ViewModel of each opening. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SignInWindowEntryTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val fakes = module {
        single<DispatcherProvider> {
            object : DispatcherProvider {
                override val main: CoroutineDispatcher = Dispatchers.Unconfined
                override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
                override val io: CoroutineDispatcher = Dispatchers.Unconfined
            }
        }
        single<AccountService> { FakeAccountService() }
    }

    @Test
    fun entry_opensDismissesAndOpensAgain() = runComposeUiTest {
        val app =
            koinApplication {
                modules(
                    accountFeatureModule,
                    fakes,
                    deletionFakesModule(DeletionFakes(FakeAccountService())),
                    syncFakesModule(),
                )
            }
        val entry = app.koin.get<SignInWindowEntry>()
        var dismissals = 0
        var isOpen by mutableStateOf(true)
        setContent {
            KoinIsolatedContext(app) {
                AppTheme {
                    if (isOpen) {
                        entry(
                            onDismiss = {
                                dismissals++
                                isOpen = false
                            },
                            onDeleteAccount = {},
                            onSettings = {},
                            onMySharedItems = null,
                        )
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithText("Not now").performClick()
        waitForIdle()
        assertEquals(1, dismissals)

        isOpen = true
        waitForIdle()
        onNodeWithText("Continue with email").performClick()
        waitForIdle()
        onNodeWithText("Sign in").assertExists()
        assertEquals(1, dismissals)
    }
}
