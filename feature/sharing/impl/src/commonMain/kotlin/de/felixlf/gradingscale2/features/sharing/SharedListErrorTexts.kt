package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_sign_in_again
import de.felixlf.gradingscale2.core.ui.resources.mine_stop_failed
import de.felixlf.gradingscale2.core.ui.resources.shared_error_not_found
import de.felixlf.gradingscale2.core.ui.resources.shared_error_other
import de.felixlf.gradingscale2.core.ui.resources.shared_error_unreachable
import de.felixlf.gradingscale2.entities.sharing.SharingError
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun listErrorOf(error: SharingError): String = stringResource(
    when (error) {
        SharingError.Unreachable -> Res.string.shared_error_unreachable
        SharingError.SignInNeeded -> Res.string.mine_sign_in_again
        else -> Res.string.shared_error_other
    },
)

@Composable
internal fun stopErrorOf(error: SharingError): String = stringResource(
    when (error) {
        SharingError.Unreachable -> Res.string.shared_error_unreachable
        SharingError.SignInNeeded -> Res.string.mine_sign_in_again
        else -> Res.string.mine_stop_failed
    },
)

@Composable
internal fun reportErrorOf(error: SharingError): String = stringResource(
    when (error) {
        SharingError.Unreachable -> Res.string.shared_error_unreachable
        SharingError.NotFound -> Res.string.shared_error_not_found
        else -> Res.string.shared_error_other
    },
)
