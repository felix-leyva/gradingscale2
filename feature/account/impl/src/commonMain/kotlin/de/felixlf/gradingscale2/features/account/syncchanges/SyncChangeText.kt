package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_another_device
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_class_deleted_here
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_class_deleted_there
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_deletion_text
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_levels_gone_text
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_not_uploaded_safe
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_others_synced
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_rubric_deleted_here
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_rubric_deleted_somewhere
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_rubric_deleted_there
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_scale_gone_locked_text
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_scale_gone_text
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_set_aside_sentence
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_set_aside_text
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What happened, naming the other device where it is surely the cause. */
@Composable
internal fun SyncChange.text(isAllElseSynced: Boolean): String = when (val notice = notice) {
    is SyncNotice.DeletedElsewhere -> notice.text()
    is SyncNotice.GradesSetAside -> notice.text()
    is SyncNotice.ClassIsBack -> notice.text()
    is SyncNotice.RubricIsBack -> notice.text()
    is SyncNotice.RubricCombined ->
        (notice.sentences() + listOfNotNull(setAside?.sentence(), levelsGone?.sentence())).joinToString(" ")
    is SyncNotice.LevelsGone -> notice.sentence()
    is SyncNotice.ScaleGone -> notice.text()
    is SyncNotice.NotAccepted -> notice.text(isAllElseSynced)
}

/** A device without a name, or none: "another device". */
@Composable
internal fun SyncNotice.deviceName(): String =
    device?.name?.takeIf(String::isNotBlank) ?: stringResource(Res.string.sync_changes_another_device)

/** Under the title of a merge which also set grades aside. */
@Composable
private fun SyncNotice.GradesSetAside.sentence(): String =
    pluralStringResource(Res.plurals.sync_changes_set_aside_sentence, grades.size, grades.size)

/** The whole text of its own line, and under the title of a merge which also left grades without a level. */
@Composable
private fun SyncNotice.LevelsGone.sentence(): String =
    pluralStringResource(Res.plurals.sync_changes_levels_gone_text, gradeCount, gradeCount)

/**
 * What brings the results back. A locked rubric cannot take another scale, but it has the levels to restore its own (#328).
 * One with own levels has none, and says "if the rubric offers it".
 */
@Composable
private fun SyncNotice.ScaleGone.text(): String = stringResource(
    if (isScaleLocked) Res.string.sync_changes_scale_gone_locked_text else Res.string.sync_changes_scale_gone_text,
)

@Composable
private fun SyncNotice.GradesSetAside.text(): String {
    val rubric = thingPhrase(SyncCollectionType.Rubrics, rubricName, evaluationName = null)
    return pluralStringResource(Res.plurals.sync_changes_set_aside_text, grades.size, rubric)
}

@Composable
private fun SyncNotice.ClassIsBack.text(): String {
    val evaluation = thingPhrase(SyncCollectionType.Evaluations, evaluationName, evaluationName = null)
    return if (wasDeletedHere) {
        stringResource(Res.string.sync_changes_class_deleted_here, evaluation, deviceName())
    } else {
        stringResource(Res.string.sync_changes_class_deleted_there, deviceName(), evaluation)
    }
}

@Composable
private fun SyncNotice.RubricIsBack.text(): String {
    val evaluation = thingPhrase(SyncCollectionType.Evaluations, evaluationName, evaluationName = null)
    return when (deleted) {
        DeletedWhere.HERE -> stringResource(Res.string.sync_changes_rubric_deleted_here, evaluation, deviceName())
        DeletedWhere.ELSEWHERE -> stringResource(Res.string.sync_changes_rubric_deleted_there, deviceName(), evaluation)
        DeletedWhere.UNKNOWN -> stringResource(Res.string.sync_changes_rubric_deleted_somewhere, evaluation, deviceName())
    }
}

@Composable
private fun SyncNotice.NotAccepted.text(isAllElseSynced: Boolean): String = when {
    isDeletion -> stringResource(Res.string.sync_changes_deletion_text)
    isAllElseSynced ->
        stringResource(Res.string.sync_changes_not_uploaded_safe) + " " + stringResource(Res.string.sync_changes_others_synced)
    else -> stringResource(Res.string.sync_changes_not_uploaded_safe)
}
