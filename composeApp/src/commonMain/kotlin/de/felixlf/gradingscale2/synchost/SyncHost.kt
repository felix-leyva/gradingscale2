package de.felixlf.gradingscale2.synchost

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect
import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.entities.sync.SyncService
import org.koin.compose.koinInject

/**
 * Starts sync and tells it whether the app is visible. It draws nothing and does not ask the release switch: that is done
 * where the service is made, and a build without sync gets [SyncOff], for which nothing else is created here.
 */
@Composable
internal fun SyncHost() {
    val sync = koinInject<SyncService>()
    if (sync !== SyncOff) SyncHostSwitchedOn(sync)
}

/** Shown and hidden are told in one effect, on the main thread: one hide too many would leave the app hidden for good. */
@Composable
private fun SyncHostSwitchedOn(sync: SyncService) {
    val visibility = koinInject<AppVisibilityState>()
    LifecycleStartEffect(sync, visibility) {
        visibility.onWindowShown()
        sync.start()
        onStopOrDispose { visibility.onWindowHidden() }
    }
}
