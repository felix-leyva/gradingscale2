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
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.uicomponents.uitext.ComposePluralUiText
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Structural: which resource and which arguments, no string loading. */
class ComposeClassesTextsTest {
    private val sut = ComposeClassesTexts()
    private val nameMissing = ComposeUiText(Res.string.rubric_criteria_name_missing)

    @Test
    fun texts_memberRemoved_gradesVariant() {
        assertEquals(
            ComposeUiText(Res.string.classes_member_removed_grades, persistentListOf("Mia Koch", "9b")),
            sut.memberRemoved("Mia Koch", "9b", keepsGrades = true),
        )
        assertEquals(
            ComposeUiText(Res.string.classes_member_removed, persistentListOf("Mia Koch", "9b")),
            sut.memberRemoved("Mia Koch", "9b", keepsGrades = false),
        )
    }

    @Test
    fun texts_blankNames_nestedNameMissing() {
        assertEquals(
            ComposeUiText(Res.string.classes_member_removed, persistentListOf(nameMissing, nameMissing)),
            sut.memberRemoved(" ", "", keepsGrades = false),
        )
        assertEquals(ComposeUiText(Res.string.classes_archived_snackbar, persistentListOf(nameMissing)), sut.classArchived(""))
    }

    @Test
    fun texts_memberAdded_newVariant() {
        assertEquals(
            ComposeUiText(Res.string.classes_member_added_new, persistentListOf("So", "9b")),
            sut.memberAdded("So", "9b", isNew = true),
        )
        assertEquals(
            ComposeUiText(Res.string.classes_member_added, persistentListOf("So", "9b")),
            sut.memberAdded("So", "9b", isNew = false),
        )
    }

    @Test
    fun texts_namesNotAdded_joinsNames_blankClassNestedNameMissing() {
        assertEquals(
            ComposeUiText(Res.string.classes_names_not_added, persistentListOf("So, Ben", "9b")),
            sut.namesNotAdded(persistentListOf("So", "Ben"), "9b"),
        )
        assertEquals(
            ComposeUiText(Res.string.classes_names_not_added, persistentListOf("So", nameMissing)),
            sut.namesNotAdded(persistentListOf("So"), " "),
        )
    }

    @Test
    fun texts_classCreated_copyPlural_andEmpty() {
        val source = CopySourceOption(classId = "9b", name = "9b", studentCount = 6, isArchived = false)
        assertEquals(
            ComposePluralUiText(Res.plurals.classes_created_copy, 6, persistentListOf("10b", 6, "9b")),
            sut.classCreated("10b", source),
        )
        assertEquals(
            ComposeUiText(Res.string.classes_created_empty, persistentListOf(ComposeUiText(Res.string.classes_unnamed_class))),
            sut.classCreated("", null),
        )
    }

    @Test
    fun texts_lifecycleAndFailures() {
        assertEquals(ComposeUiText(Res.string.classes_restored_snackbar, persistentListOf("9b")), sut.classRestored("9b"))
        assertEquals(ComposeUiText(Res.string.classes_deleted_snackbar, persistentListOf("9b")), sut.classDeleted("9b"))
        assertEquals(ComposeUiText(Res.string.classes_create_failed), sut.createFailed)
        assertEquals(ComposeUiText(Res.string.classes_delete_failed), sut.deleteClassFailed)
        assertEquals(ComposeUiText(Res.string.rubric_evaluation_save_failed), sut.saveFailed)
        assertEquals(ComposeUiText(Res.string.classes_undo_failed), sut.undoFailed)
    }

    @Test
    fun texts_studentSnackbars() {
        assertEquals(
            ComposeUiText(Res.string.classes_student_removed_from, persistentListOf("Lena Hoffmann", "9b")),
            sut.studentRemovedFrom("Lena Hoffmann", "9b"),
        )
        assertEquals(
            ComposeUiText(Res.string.classes_member_added, persistentListOf("Lena Hoffmann", "Spanish club")),
            sut.studentAddedTo("Lena Hoffmann", "Spanish club"),
        )
        assertEquals(
            ComposeUiText(Res.string.classes_student_deleted, persistentListOf("Lena Hoffmann")),
            sut.studentDeleted("Lena Hoffmann"),
        )
        assertEquals(ComposeUiText(Res.string.classes_student_delete_failed), sut.deleteStudentFailed)
    }

    @Test
    fun texts_studentSnackbars_blankNames_nestedNameMissing() {
        assertEquals(
            ComposeUiText(Res.string.classes_student_removed_from, persistentListOf(nameMissing, nameMissing)),
            sut.studentRemovedFrom("", " "),
        )
        assertEquals(ComposeUiText(Res.string.classes_member_added, persistentListOf(nameMissing, "9a")), sut.studentAddedTo(" ", "9a"))
        assertEquals(ComposeUiText(Res.string.classes_student_deleted, persistentListOf(nameMissing)), sut.studentDeleted(""))
    }

    @Test
    fun studentsAdded_pluralOnCount_blankClassNestedNameMissing() {
        assertEquals(ComposePluralUiText(Res.plurals.classes_students_added, 3, persistentListOf(3, "9b")), sut.studentsAdded(3, "9b"))
        assertEquals(ComposePluralUiText(Res.plurals.classes_students_added, 1, persistentListOf(1, "9b")), sut.studentsAdded(1, "9b"))
        assertEquals(
            ComposePluralUiText(Res.plurals.classes_students_added, 2, persistentListOf(2, nameMissing)),
            sut.studentsAdded(2, " "),
        )
    }
}
