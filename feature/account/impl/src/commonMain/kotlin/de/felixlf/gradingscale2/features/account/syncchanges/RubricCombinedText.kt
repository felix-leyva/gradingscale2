package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_criteria_both
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_criteria_kept
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_criteria_taken
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_descriptors_both
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_descriptors_kept
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_descriptors_taken
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_levels_both
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_levels_kept
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_levels_taken
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_name_both
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_name_kept
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_name_taken
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_subject_both
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_subject_kept
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_subject_taken
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import org.jetbrains.compose.resources.stringResource

/** The criteria first: they decide what the grades are about. */
private val TOLD_PARTS =
    listOf(RubricPart.Criteria, RubricPart.Levels, RubricPart.Name, RubricPart.Subject, RubricPart.Descriptors)

/** One sentence for each part of the rubric in which the two devices differed. */
@Composable
internal fun SyncNotice.RubricCombined.sentences(): List<String> = TOLD_PARTS.mapNotNull { part ->
    val sentences = part.sentences()
    when {
        part in taken && part in overruled -> stringResource(sentences.both, deviceName())
        part in taken -> stringResource(sentences.taken, deviceName())
        part in overruled -> stringResource(sentences.kept)
        else -> null
    }
}

private fun RubricPart.sentences(): PartSentences = when (this) {
    RubricPart.Criteria -> PartSentences(
        taken = Res.string.sync_changes_criteria_taken,
        kept = Res.string.sync_changes_criteria_kept,
        both = Res.string.sync_changes_criteria_both,
    )
    RubricPart.Levels -> PartSentences(
        taken = Res.string.sync_changes_levels_taken,
        kept = Res.string.sync_changes_levels_kept,
        both = Res.string.sync_changes_levels_both,
    )
    RubricPart.Name -> PartSentences(
        taken = Res.string.sync_changes_name_taken,
        kept = Res.string.sync_changes_name_kept,
        both = Res.string.sync_changes_name_both,
    )
    RubricPart.Subject -> PartSentences(
        taken = Res.string.sync_changes_subject_taken,
        kept = Res.string.sync_changes_subject_kept,
        both = Res.string.sync_changes_subject_both,
    )
    RubricPart.Descriptors -> PartSentences(
        taken = Res.string.sync_changes_descriptors_taken,
        kept = Res.string.sync_changes_descriptors_kept,
        both = Res.string.sync_changes_descriptors_both,
    )
}
