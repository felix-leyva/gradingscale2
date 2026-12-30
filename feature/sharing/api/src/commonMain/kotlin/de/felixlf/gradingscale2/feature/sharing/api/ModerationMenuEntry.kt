package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable

fun interface ModerationMenuEntry {
    /**
     * Four actions, anchored where it is composed: report or hide the item, report or block who shared it. It only reports
     * the choice, after [onDismiss].
     */
    @Composable
    operator fun invoke(
        target: ModerationTarget,
        expanded: Boolean,
        onDismiss: () -> Unit,
        onReportItem: () -> Unit,
        onHide: () -> Unit,
        onReportPerson: () -> Unit,
        onBlock: () -> Unit,
    )
}
