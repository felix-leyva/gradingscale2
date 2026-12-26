package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The account button for navigation rails. Narrow rails pass showLabel = false; screen readers still get the words. */
fun interface AccountRailItemEntry {
    @Composable
    operator fun invoke(modifier: Modifier, showLabel: Boolean, onClick: () -> Unit)
}
