package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable

/** Sheet or dialog to report who shared [ModerationTarget]. It closes by itself once the report has arrived. */
fun interface PersonReportWindowEntry {
    @Composable
    operator fun invoke(target: ModerationTarget, onDismiss: () -> Unit)
}
