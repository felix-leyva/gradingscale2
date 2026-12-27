package de.felixlf.gradingscale2.features.classes.components

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_archived_snackbar
import de.felixlf.gradingscale2.core.ui.resources.classes_create_failed
import de.felixlf.gradingscale2.core.ui.resources.classes_created_copy
import de.felixlf.gradingscale2.core.ui.resources.classes_created_empty
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_failed
import de.felixlf.gradingscale2.core.ui.resources.classes_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.classes_member_added
import de.felixlf.gradingscale2.core.ui.resources.classes_member_added_new
import de.felixlf.gradingscale2.core.ui.resources.classes_member_removed
import de.felixlf.gradingscale2.core.ui.resources.classes_member_removed_grades
import de.felixlf.gradingscale2.core.ui.resources.classes_names_not_added
import de.felixlf.gradingscale2.core.ui.resources.classes_restored_snackbar
import de.felixlf.gradingscale2.core.ui.resources.classes_student_delete_failed
import de.felixlf.gradingscale2.core.ui.resources.classes_student_deleted
import de.felixlf.gradingscale2.core.ui.resources.classes_student_removed_from
import de.felixlf.gradingscale2.core.ui.resources.classes_students_added
import de.felixlf.gradingscale2.core.ui.resources.classes_undo_failed
import de.felixlf.gradingscale2.core.ui.resources.classes_unnamed_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save_failed
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.uicomponents.uitext.uiTextOf
import kotlinx.collections.immutable.ImmutableList

/** The only place where classes UIModel texts touch Res.string; a blank name becomes a nested "Name missing". */
internal class ComposeClassesTexts : ClassesTexts {
    override fun memberRemoved(studentName: String, className: String, keepsGrades: Boolean): UiText = uiTextOf(
        if (keepsGrades) Res.string.classes_member_removed_grades else Res.string.classes_member_removed,
        nameOrMissing(studentName),
        nameOrMissing(className),
    )

    override fun memberAdded(studentName: String, className: String, isNew: Boolean): UiText = uiTextOf(
        if (isNew) Res.string.classes_member_added_new else Res.string.classes_member_added,
        nameOrMissing(studentName),
        nameOrMissing(className),
    )

    override fun classCreated(name: String, copiedFrom: CopySourceOption?): UiText {
        val label: Any = if (name.isBlank()) uiTextOf(Res.string.classes_unnamed_class) else name
        return copiedFrom?.let { source ->
            uiTextOf(Res.plurals.classes_created_copy, source.studentCount, label, source.studentCount, nameOrMissing(source.name))
        } ?: uiTextOf(Res.string.classes_created_empty, label)
    }

    override fun classArchived(className: String): UiText = uiTextOf(Res.string.classes_archived_snackbar, nameOrMissing(className))

    override fun classRestored(className: String): UiText = uiTextOf(Res.string.classes_restored_snackbar, nameOrMissing(className))

    override fun classDeleted(className: String): UiText = uiTextOf(Res.string.classes_deleted_snackbar, nameOrMissing(className))

    override fun studentRemovedFrom(studentName: String, className: String): UiText =
        uiTextOf(Res.string.classes_student_removed_from, nameOrMissing(studentName), nameOrMissing(className))

    override fun studentAddedTo(studentName: String, className: String): UiText =
        uiTextOf(Res.string.classes_member_added, nameOrMissing(studentName), nameOrMissing(className))

    override fun studentDeleted(studentName: String): UiText = uiTextOf(Res.string.classes_student_deleted, nameOrMissing(studentName))

    override fun studentsAdded(count: Int, className: String): UiText =
        uiTextOf(Res.plurals.classes_students_added, count, count, nameOrMissing(className))

    override fun namesNotAdded(names: ImmutableList<String>, className: String): UiText =
        uiTextOf(Res.string.classes_names_not_added, names.joinToString(), nameOrMissing(className))

    override val createFailed: UiText = uiTextOf(Res.string.classes_create_failed)

    override val deleteClassFailed: UiText = uiTextOf(Res.string.classes_delete_failed)

    override val deleteStudentFailed: UiText = uiTextOf(Res.string.classes_student_delete_failed)

    override val saveFailed: UiText = uiTextOf(Res.string.rubric_evaluation_save_failed)

    override val undoFailed: UiText = uiTextOf(Res.string.classes_undo_failed)

    private fun nameOrMissing(name: String): Any = if (name.isBlank()) uiTextOf(Res.string.rubric_criteria_name_missing) else name
}
