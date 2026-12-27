package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_error_newer_app
import de.felixlf.gradingscale2.core.ui.resources.shared_error_not_found
import de.felixlf.gradingscale2.core.ui.resources.shared_error_other
import de.felixlf.gradingscale2.core.ui.resources.shared_error_unreachable
import de.felixlf.gradingscale2.entities.sharing.SharingError
import org.jetbrains.compose.resources.stringResource

/** What a reader can meet; the errors of publishing are the business of the share form. */
@Composable
internal fun SharingError.message(): String = stringResource(
    when (this) {
        SharingError.Unreachable -> Res.string.shared_error_unreachable
        SharingError.NotFound -> Res.string.shared_error_not_found
        SharingError.NewerApp -> Res.string.shared_error_newer_app
        else -> Res.string.shared_error_other
    },
)

/** A removed item stays removed, and a newer format needs an app update. */
internal fun SharingError.canRetry(): Boolean = this != SharingError.NotFound && this != SharingError.NewerApp
