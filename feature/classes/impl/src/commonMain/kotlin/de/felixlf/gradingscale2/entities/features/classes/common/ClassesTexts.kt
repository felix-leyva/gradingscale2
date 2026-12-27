package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.ImmutableList

/**
 * Every user text a classes UIModel or collaborator produces (presentation-uimodel §4): UIModels hold UiText, never a
 * StringResource. Names are passed raw; a blank name reads "Name missing" (or "The class" for a new class) inside the
 * implementation, so no UIModel needs to know that rule.
 */
internal interface ClassesTexts {
    fun memberRemoved(studentName: String, className: String, keepsGrades: Boolean): UiText

    fun memberAdded(studentName: String, className: String, isNew: Boolean): UiText

    /** [copiedFrom] null = "“10b” created. Now add its students."; else a plural on its student count. */
    fun classCreated(name: String, copiedFrom: CopySourceOption?): UiText

    fun classArchived(className: String): UiText

    fun classRestored(className: String): UiText

    fun classDeleted(className: String): UiText

    /** A chip's ×: "Lena Hoffmann removed from 9b. Their grades stay." */
    fun studentRemovedFrom(studentName: String, className: String): UiText

    fun studentAddedTo(studentName: String, className: String): UiText

    fun studentDeleted(studentName: String): UiText

    /** Plural on [count]: "1 student added to 9b." / "3 students added to 9b."; blank class → "Name missing". */
    fun studentsAdded(count: Int, className: String): UiText

    /** Quick add: "Couldn't add So, Ben to 9b. Try again." */
    fun namesNotAdded(names: ImmutableList<String>, className: String): UiText

    val createFailed: UiText

    val deleteClassFailed: UiText

    val deleteStudentFailed: UiText

    /** A failed add (not quick add), remove or archive write: the generic "Couldn't save the change." */
    val saveFailed: UiText

    val undoFailed: UiText
}
