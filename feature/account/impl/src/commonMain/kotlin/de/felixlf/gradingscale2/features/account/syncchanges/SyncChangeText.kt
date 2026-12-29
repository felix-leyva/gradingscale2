package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_another_device
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_class_deleted_here
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_class_deleted_there
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_deletion_text
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_not_uploaded_safe
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_others_synced
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_set_aside_sentence
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_set_aside_text
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_named
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_rubric
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What happened, naming the other device. */
@Composable
internal fun SyncChange.text(isAllElseSynced: Boolean): String = when (val notice = notice) {
    is SyncNotice.DeletedElsewhere -> notice.text()
    is SyncNotice.GradesSetAside -> notice.text()
    is SyncNotice.ClassIsBack -> notice.text()
    is SyncNotice.RubricCombined -> (notice.sentences() + listOfNotNull(setAside?.sentence())).joinToString(" ")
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

@Composable
private fun SyncNotice.GradesSetAside.text(): String {
    val rubric = rubricName?.let { stringResource(Res.string.sync_changes_thing_named, it) }
        ?: stringResource(Res.string.sync_changes_thing_rubric)
    return pluralStringResource(Res.plurals.sync_changes_set_aside_text, grades.size, rubric, deviceName())
}

@Composable
private fun SyncNotice.ClassIsBack.text(): String = if (wasDeletedHere) {
    stringResource(Res.string.sync_changes_class_deleted_here, evaluationName, deviceName())
} else {
    stringResource(Res.string.sync_changes_class_deleted_there, deviceName(), evaluationName)
}

@Composable
private fun SyncNotice.NotAccepted.text(isAllElseSynced: Boolean): String = when {
    isDeletion -> stringResource(Res.string.sync_changes_deletion_text)
    isAllElseSynced ->
        stringResource(Res.string.sync_changes_not_uploaded_safe) + " " + stringResource(Res.string.sync_changes_others_synced)
    else -> stringResource(Res.string.sync_changes_not_uploaded_safe)
}
