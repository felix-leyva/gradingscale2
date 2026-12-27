package de.felixlf.gradingscale2

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.account.AccountHost
import de.felixlf.gradingscale2.export.ExportSaverHost
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.MainNavHost
import de.felixlf.gradingscale2.scaffold.AppNavigationSuite

/** Everything of [App] below the theme. The navigation tests draw this too, so they test the real wiring. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun AppShell(appNavController: AppNavController, modifier: Modifier = Modifier) {
    SharedTransitionLayout(modifier = modifier) {
        val appState = remember(this) { AppState(sharedTransitionScope = this) }
        CompositionLocalProvider(LocalAppState provides appState) {
            ExportSaverHost()
            AccountHost { account ->
                AppNavigationSuite(appNavController = appNavController, account = account) {
                    MainNavHost(appNavController = appNavController)
                }
            }
        }
    }
}
