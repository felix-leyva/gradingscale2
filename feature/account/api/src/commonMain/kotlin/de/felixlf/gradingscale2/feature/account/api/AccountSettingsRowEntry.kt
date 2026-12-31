package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable

/** The way from the settings to the account, with its state in words. */
fun interface AccountSettingsRowEntry {
    @Composable
    operator fun invoke(onClick: () -> Unit)
}
