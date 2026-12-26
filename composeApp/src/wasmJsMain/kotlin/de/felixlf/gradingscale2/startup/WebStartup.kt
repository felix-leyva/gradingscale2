package de.felixlf.gradingscale2.startup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import arrow.core.Either
import de.felixlf.gradingscale2.App
import de.felixlf.gradingscale2.db.WebDatabaseOpener
import de.felixlf.gradingscale2.db.WebDatabaseState
import de.felixlf.gradingscale2.theme.AppTheme
import io.github.aakira.napier.Napier
import org.koin.compose.koinInject

/**
 * Opens the database and only then composes [App]: any ViewModel before that could write (the built-in grade scales are
 * generated on first use) into a database the user's data has not been copied to yet.
 */
@Composable
internal fun WebStartup(opener: WebDatabaseOpener = koinInject()) {
    var status by remember { mutableStateOf<StartupStatus?>(StartupStatus.Loading) }
    LaunchedEffect(opener) {
        status = open(
            opener = opener,
            onOpenElsewhere = { status = StartupStatus.OpenElsewhere },
            onLockAcquired = { status = StartupStatus.Loading },
        )
    }
    when (val current = status) {
        null -> App()
        else -> AppTheme { StartupStatusContent(current) }
    }
}

/** Null once the app may be shown. */
private suspend fun open(
    opener: WebDatabaseOpener,
    onOpenElsewhere: () -> Unit,
    onLockAcquired: () -> Unit,
): StartupStatus? =
    Either.catch { opener.open(onOpenElsewhere, onLockAcquired) }.fold(
        ifLeft = {
            Napier.e { "The app could not start: ${it::class.simpleName}" }
            StartupStatus.OpenFailed
        },
        ifRight = { state ->
            when (state) {
                WebDatabaseState.Ready -> null
                WebDatabaseState.CannotStore -> StartupStatus.CannotStore
                WebDatabaseState.OpenFailed -> StartupStatus.OpenFailed
                WebDatabaseState.MigrationFailed -> StartupStatus.MigrationFailed
            }
        },
    )
