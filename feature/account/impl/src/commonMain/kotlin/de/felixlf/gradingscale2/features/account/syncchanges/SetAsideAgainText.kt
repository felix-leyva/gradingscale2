package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_again
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_again_criteria
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SetAsideSummary
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** How to use the grades again: they are never put back by themselves. */
@Composable
internal fun setAsideAgainText(summary: SetAsideSummary, gradeCount: Int): String = if (summary.hasOneCriterion) {
    pluralStringResource(Res.plurals.sync_set_aside_again, gradeCount)
} else {
    stringResource(Res.string.sync_set_aside_again_criteria)
}
