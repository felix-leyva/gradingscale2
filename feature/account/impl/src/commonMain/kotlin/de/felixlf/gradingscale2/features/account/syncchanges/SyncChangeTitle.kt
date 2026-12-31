package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_class_back_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_class_back_unnamed
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_combined_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_deleted_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_deletion_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_levels_gone_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_not_uploaded_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_rubric_back_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_rubric_back_unnamed
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_scale_gone_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_set_aside_title
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.uicomponents.classText
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The thing that the line is about. */
@Composable
internal fun SyncChange.title(): String = when (val notice = notice) {
    is SyncNotice.DeletedElsewhere -> notice.title()
    is SyncNotice.GradesSetAside -> pluralStringResource(Res.plurals.sync_changes_set_aside_title, notice.grades.size, notice.grades.size)
    is SyncNotice.ClassIsBack ->
        classText(notice.className)?.let { stringResource(Res.string.sync_changes_class_back_title, it) }
            ?: stringResource(Res.string.sync_changes_class_back_unnamed)
    is SyncNotice.RubricIsBack -> notice.title()
    is SyncNotice.RubricCombined -> notice.title()
    is SyncNotice.LevelsGone -> notice.title()
    is SyncNotice.ScaleGone -> notice.title()
    is SyncNotice.NotAccepted -> notice.title()
}

/** A pupil stands with the name alone; everything else is said as a phrase, so that a name is never taken for the thing. */
@Composable
private fun SyncNotice.DeletedElsewhere.title(): String {
    val pupil = name.takeIf { subject.collection == SyncCollectionType.Students && !it.isNullOrBlank() }
    if (pupil != null) return stringResource(Res.string.sync_changes_deleted_title, pupil)
    val thing = thingPhrase(subject.collection, name, evaluationName)
    return stringResource(Res.string.sync_changes_deleted_title, thing).startingWithCapital()
}

@Composable
private fun SyncNotice.RubricIsBack.title(): String {
    if (rubricName.isBlank()) return stringResource(Res.string.sync_changes_rubric_back_unnamed)
    val rubric = thingPhrase(SyncCollectionType.Rubrics, rubricName, evaluationName = null)
    return stringResource(Res.string.sync_changes_rubric_back_title, rubric)
}

@Composable
private fun SyncNotice.RubricCombined.title(): String {
    val rubric = thingPhrase(SyncCollectionType.Rubrics, rubricName, evaluationName = null)
    return stringResource(Res.string.sync_changes_combined_title, rubric).startingWithCapital()
}

@Composable
private fun SyncNotice.LevelsGone.title(): String {
    val rubric = thingPhrase(SyncCollectionType.Rubrics, rubricName, evaluationName = null)
    return stringResource(Res.string.sync_changes_levels_gone_title, rubric, deviceName())
}

@Composable
private fun SyncNotice.ScaleGone.title(): String {
    val rubric = thingPhrase(SyncCollectionType.Rubrics, rubricName, evaluationName = null)
    return stringResource(Res.string.sync_changes_scale_gone_title, rubric, deviceName())
}

@Composable
private fun SyncNotice.NotAccepted.title(): String {
    val title = if (isDeletion) Res.string.sync_changes_deletion_title else Res.string.sync_changes_not_uploaded_title
    return stringResource(title, thingPhrase(subject.collection, name, evaluationName)).startingWithCapital()
}

private fun String.startingWithCapital(): String = replaceFirstChar { it.uppercase() }
