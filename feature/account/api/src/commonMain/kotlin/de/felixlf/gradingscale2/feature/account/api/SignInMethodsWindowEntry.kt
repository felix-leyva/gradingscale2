package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable

/**
 * The ways to sign in as a sheet or dialog, for the account panel. The sign-in window leads there by itself only after a
 * sign-in that leaves a way to add.
 */
fun interface SignInMethodsWindowEntry {
    @Composable
    operator fun invoke(onDismiss: () -> Unit)
}
