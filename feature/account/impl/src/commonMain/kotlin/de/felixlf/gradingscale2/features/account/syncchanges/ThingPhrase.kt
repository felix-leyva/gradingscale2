package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_class
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_evaluation
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_grade
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_grade_in
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_grade_named
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_grade_named_in
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_level
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_level_named
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_member
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_member_named
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_named
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_roster
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_roster_in
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_roster_named
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_roster_named_in
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_rubric
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_scale
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_student
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_thing_student_named
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The thing of [collection] in words: "“Oral exam”", "a grade of Lena Hoffmann in “Term 1”". For a level, [name] is that of
 * its scale; for what belongs to a pupil, that of the pupil; [evaluationName] only for an entry or grade in an evaluation.
 */
@Composable
internal fun thingPhrase(collection: SyncCollectionType, name: String?, evaluationName: String?): String {
    val known = name?.takeIf(String::isNotBlank)
    val evaluation = evaluationName?.takeIf(String::isNotBlank)
    return when (collection) {
        SyncCollectionType.GradeScales -> named(Res.string.sync_changes_thing_named, known, Res.string.sync_changes_thing_scale)
        SyncCollectionType.Rubrics -> named(Res.string.sync_changes_thing_named, known, Res.string.sync_changes_thing_rubric)
        SyncCollectionType.Classes -> named(Res.string.sync_changes_thing_named, known, Res.string.sync_changes_thing_class)
        SyncCollectionType.Evaluations -> named(Res.string.sync_changes_thing_named, known, Res.string.sync_changes_thing_evaluation)
        SyncCollectionType.Students ->
            named(Res.string.sync_changes_thing_student_named, known, Res.string.sync_changes_thing_student)
        SyncCollectionType.Grades -> named(Res.string.sync_changes_thing_level_named, known, Res.string.sync_changes_thing_level)
        SyncCollectionType.ClassMembers ->
            named(Res.string.sync_changes_thing_member_named, known, Res.string.sync_changes_thing_member)
        SyncCollectionType.RosterRows -> inEvaluation(
            known,
            evaluation,
            both = Res.string.sync_changes_thing_roster_named_in,
            nameOnly = Res.string.sync_changes_thing_roster_named,
            evaluationOnly = Res.string.sync_changes_thing_roster_in,
            neither = Res.string.sync_changes_thing_roster,
        )
        SyncCollectionType.CriterionGrades -> inEvaluation(
            known,
            evaluation,
            both = Res.string.sync_changes_thing_grade_named_in,
            nameOnly = Res.string.sync_changes_thing_grade_named,
            evaluationOnly = Res.string.sync_changes_thing_grade_in,
            neither = Res.string.sync_changes_thing_grade,
        )
    }
}

@Composable
private fun named(withName: StringResource, name: String?, withoutName: StringResource): String =
    if (name == null) stringResource(withoutName) else stringResource(withName, name)

@Composable
private fun inEvaluation(
    name: String?,
    evaluationName: String?,
    both: StringResource,
    nameOnly: StringResource,
    evaluationOnly: StringResource,
    neither: StringResource,
): String = when {
    name != null && evaluationName != null -> stringResource(both, name, evaluationName)
    name != null -> stringResource(nameOnly, name)
    evaluationName != null -> stringResource(evaluationOnly, evaluationName)
    else -> stringResource(neither)
}
