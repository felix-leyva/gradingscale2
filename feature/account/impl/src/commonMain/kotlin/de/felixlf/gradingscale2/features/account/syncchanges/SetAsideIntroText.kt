package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_no_result
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_one_criterion
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_several_criteria
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_unnamed_criterion
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SetAsideSummary
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Why the grades are here, and that they count nowhere. */
@Composable
internal fun SyncNotice.GradesSetAside.introText(summary: SetAsideSummary): String {
    val rubric = thingPhrase(SyncCollectionType.Rubrics, rubricName, evaluationName = null)
    val criterionName = summary.criterionName
    val cause = when {
        criterionName != null -> stringResource(Res.string.sync_set_aside_one_criterion, criterionName, rubric)
        summary.hasOneCriterion -> stringResource(Res.string.sync_set_aside_unnamed_criterion, rubric)
        else -> stringResource(Res.string.sync_set_aside_several_criteria, rubric)
    }
    return cause + " " + pluralStringResource(Res.plurals.sync_set_aside_no_result, grades.size)
}
