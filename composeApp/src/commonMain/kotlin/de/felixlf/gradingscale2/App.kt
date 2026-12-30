package de.felixlf.gradingscale2

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.network.DiagnosticsProvider
import de.felixlf.gradingscale2.navigation.rememberAppNavController
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import de.felixlf.gradingscale2.utils.rememberDeviceDecimalSeparator
import org.koin.compose.koinInject

// Public because :androidApp calls this from its MainActivity since the AGP 9 module split
@Composable
fun App() {
    val diagnosticsProvider = koinInject<DiagnosticsProvider>()
    LaunchedEffect(Unit) { diagnosticsProvider.initDiagnostics() }
    val appNavController = rememberAppNavController()

    CompositionLocalProvider(LocalDecimalSeparator provides rememberDeviceDecimalSeparator()) {
        AppTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                AppShell(appNavController = appNavController, modifier = Modifier.fillMaxSize())
                if (BuildConfigs.IS_DEVELOPMENT) DevelopmentMark(modifier = Modifier.align(Alignment.TopCenter))
            }
        }
    }
}
