package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.ImmutableList

/** Texts as readable Dynamic values ("memberRemoved:Mia Koch:9b:true"), so tests assert what a snackbar says. */
internal object FakeClassesTexts : ClassesTexts {
    override fun memberRemoved(studentName: String, className: String, keepsGrades: Boolean): UiText =
        UiText.Dynamic("memberRemoved:$studentName:$className:$keepsGrades")

    override fun memberAdded(studentName: String, className: String, isNew: Boolean): UiText =
        UiText.Dynamic("memberAdded:$studentName:$className:$isNew")

    override fun classCreated(name: String, copiedFrom: CopySourceOption?): UiText =
        UiText.Dynamic("classCreated:$name:" + (copiedFrom?.let { "${it.name}:${it.studentCount}" } ?: "-"))

    override fun classArchived(className: String): UiText = UiText.Dynamic("classArchived:$className")

    override fun classRestored(className: String): UiText = UiText.Dynamic("classRestored:$className")

    override fun classDeleted(className: String): UiText = UiText.Dynamic("classDeleted:$className")

    override fun studentRemovedFrom(studentName: String, className: String): UiText =
        UiText.Dynamic("studentRemovedFrom:$studentName:$className")

    override fun studentAddedTo(studentName: String, className: String): UiText = UiText.Dynamic("studentAddedTo:$studentName:$className")

    override fun studentDeleted(studentName: String): UiText = UiText.Dynamic("studentDeleted:$studentName")

    override fun studentsAdded(count: Int, className: String): UiText = UiText.Dynamic("studentsAdded:$count:$className")

    override fun namesNotAdded(names: ImmutableList<String>, className: String): UiText =
        UiText.Dynamic("namesNotAdded:${names.joinToString("|")}:$className")

    override val createFailed: UiText = UiText.Dynamic("createFailed")

    override val deleteClassFailed: UiText = UiText.Dynamic("deleteClassFailed")

    override val deleteStudentFailed: UiText = UiText.Dynamic("deleteStudentFailed")

    override val saveFailed: UiText = UiText.Dynamic("saveFailed")

    override val undoFailed: UiText = UiText.Dynamic("undoFailed")
}
