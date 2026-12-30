package de.felixlf.gradingscale2

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.account.AccountHost
import de.felixlf.gradingscale2.coachmark.CoachMarkHost
import de.felixlf.gradingscale2.export.ExportSaverHost
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.MainNavHost
import de.felixlf.gradingscale2.navigation.closeScreensAboveLists
import de.felixlf.gradingscale2.navigation.leaveScreens
import de.felixlf.gradingscale2.scaffold.AppNavigationSuite
import de.felixlf.gradingscale2.settings.SettingsHost
import de.felixlf.gradingscale2.synchost.SyncHost
import org.koin.compose.koinInject

/** Everything of [App] below the theme. The navigation tests draw this too, so they test the real wiring. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun AppShell(appNavController: AppNavController, modifier: Modifier = Modifier) {
    SyncHost()
    SharedTransitionLayout(modifier = modifier) {
        val appState = remember(this) { AppState(sharedTransitionScope = this) }
        CompositionLocalProvider(LocalAppState provides appState) {
            ExportSaverHost()
            val snackbarHostState = koinInject<SnackbarHostState>()
            SettingsHost { isSettingsOpen, onOpenSettings ->
                AccountHost(
                    leaveScreens = { appNavController.leaveScreens(snackbarHostState) },
                    closeScreens = { appNavController.closeScreensAboveLists(snackbarHostState) },
                    onOpenRubric = appNavController::openCopy,
                    onOpenClass = appNavController::openClass,
                    onOpenSettings = onOpenSettings,
                    isSettingsOpen = isSettingsOpen,
                ) { account ->
                    CoachMarkHost(appNavController = appNavController) {
                        AppNavigationSuite(appNavController, account = account, onOpenSettings = onOpenSettings) {
                            MainNavHost(appNavController = appNavController, onOpenSettings = onOpenSettings)
                        }
                    }
                }
            }
        }
    }
}
