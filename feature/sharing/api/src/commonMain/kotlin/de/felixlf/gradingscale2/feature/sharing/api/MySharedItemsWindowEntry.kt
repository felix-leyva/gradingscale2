package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable

/** "My shared items" as a sheet or dialog of its own, for the account windows (#121), also signed out. */
fun interface MySharedItemsWindowEntry {
    @Composable
    operator fun invoke(onDismiss: () -> Unit)
}
