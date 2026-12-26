package de.felixlf.gradingscale2.startup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.startup_cannot_store
import de.felixlf.gradingscale2.core.ui.resources.startup_loading
import de.felixlf.gradingscale2.core.ui.resources.startup_migration_failed
import de.felixlf.gradingscale2.core.ui.resources.startup_open_elsewhere
import de.felixlf.gradingscale2.core.ui.resources.startup_open_failed
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The whole page while there is no app to show: one message, never a blank page. */
@Composable
internal fun StartupStatusContent(status: StartupStatus, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (status == StartupStatus.Loading) CircularProgressIndicator()
            Text(
                text = stringResource(status.message()),
                modifier = Modifier.widthIn(max = 480.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun StartupStatus.message(): StringResource = when (this) {
    StartupStatus.Loading -> Res.string.startup_loading
    StartupStatus.OpenElsewhere -> Res.string.startup_open_elsewhere
    StartupStatus.CannotStore -> Res.string.startup_cannot_store
    StartupStatus.OpenFailed -> Res.string.startup_open_failed
    StartupStatus.MigrationFailed -> Res.string.startup_migration_failed
}

@FormFactorPreviews
@Composable
private fun StartupLoadingPreview() = AppTheme {
    StartupStatusContent(StartupStatus.Loading)
}

@Preview
@Composable
private fun StartupOpenElsewherePreview() = AppTheme {
    StartupStatusContent(StartupStatus.OpenElsewhere)
}

@Preview
@Composable
private fun StartupCannotStorePreview() = AppTheme {
    StartupStatusContent(StartupStatus.CannotStore)
}

@Preview
@Composable
private fun StartupOpenFailedPreview() = AppTheme {
    StartupStatusContent(StartupStatus.OpenFailed)
}

@Preview
@Composable
private fun StartupMigrationFailedPreview() = AppTheme {
    StartupStatusContent(StartupStatus.MigrationFailed)
}
