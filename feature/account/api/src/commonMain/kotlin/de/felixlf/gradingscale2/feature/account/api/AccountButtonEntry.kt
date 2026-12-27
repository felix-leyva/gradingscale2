package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The account button for title bars; it follows the session by itself, so screens need not know accounts. */
fun interface AccountButtonEntry {
    @Composable
    operator fun invoke(modifier: Modifier, onClick: () -> Unit)
}
