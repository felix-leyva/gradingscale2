package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable

/** The mark on the gear: something about the account waits for the teacher. Follows the session by itself. */
fun interface AccountWarningMarkEntry {
    @Composable
    operator fun invoke()
}
