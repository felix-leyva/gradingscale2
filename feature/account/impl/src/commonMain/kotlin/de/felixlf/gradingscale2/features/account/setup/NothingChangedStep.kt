package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_close
import de.felixlf.gradingscale2.core.ui.resources.first_sync_nothing_offline
import de.felixlf.gradingscale2.core.ui.resources.first_sync_nothing_paused
import de.felixlf.gradingscale2.core.ui.resources.first_sync_nothing_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_nothing_try_later
import de.felixlf.gradingscale2.core.ui.resources.first_sync_try_again
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.features.account.delete.CenteredLink
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** An answer could not be carried out. A paused sync cannot be tried again from here. */
@Composable
internal fun NothingChangedStep(obstacle: SetupObstacle, isBusy: Boolean, onCommand: (FirstSyncCommand) -> Unit = {}) =
    StepColumn(title = stringResource(Res.string.first_sync_nothing_title)) {
        val reason = when (obstacle) {
            SetupObstacle.Offline -> Res.string.first_sync_nothing_offline
            SetupObstacle.TryLater -> Res.string.first_sync_nothing_try_later
            is SetupObstacle.Paused -> Res.string.first_sync_nothing_paused
        }
        Text(text = stringResource(reason))
        if (obstacle !is SetupObstacle.Paused) {
            PrimaryButton(text = stringResource(Res.string.first_sync_try_again), isBusy = isBusy) {
                onCommand(FirstSyncCommand.TryAgain)
            }
        }
        CenteredLink(text = stringResource(Res.string.first_sync_close), enabled = true) { onCommand(FirstSyncCommand.Close) }
    }

@Preview(widthDp = 390)
@Composable
private fun NothingChangedStepPreview() = AppTheme(darkTheme = false) {
    Surface { NothingChangedStep(SetupObstacle.Offline, isBusy = false) }
}
