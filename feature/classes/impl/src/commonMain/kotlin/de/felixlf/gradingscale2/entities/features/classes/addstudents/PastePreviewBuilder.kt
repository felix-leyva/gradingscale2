package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.PasteMatch
import de.felixlf.gradingscale2.entities.rubric.PastedName
import de.felixlf.gradingscale2.entities.rubric.StudentNameMatcher
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * Pure: draft text + overrides → PasteMatch → rows. Confirm calls the same [match], so the preview and the write never
 * disagree; every parsing and matching rule stays in the domain.
 */
internal object PastePreviewBuilder {
    fun match(schoolClass: SchoolClass, students: ImmutableList<StudentWithClasses>, draft: AddStudentsDraft): PasteMatch =
        StudentNameMatcher.matchPaste(draft.pasteText, schoolClass, students, draft.differentPersonRows.keys.toImmutableSet())

    fun of(schoolClass: SchoolClass, students: ImmutableList<StudentWithClasses>, draft: AddStudentsDraft): PastePreview {
        val match = match(schoolClass, students, draft)
        return PastePreview(
            text = draft.pasteText,
            rows = match.rows.map { rowOf(it, schoolClass.id) }.toImmutableList(),
            nameCount = match.nameCount,
            newCount = match.newCount,
            existingCount = match.existingCount,
            skippedCount = match.skippedCount,
        )
    }

    private fun rowOf(pasted: PastedName, openClassId: String): PasteRowItem = PasteRowItem(
        index = pasted.index,
        name = pasted.name,
        status = when (pasted) {
            is PastedName.New -> PasteRowStatus.New(hasSameNameStudent = pasted.hasSameNameStudent)
            is PastedName.Existing -> PasteRowStatus.Existing(
                studentId = pasted.student.student.id,
                classes = StudentClassesLineBuilder.of(pasted.student, openClassId),
            )
            is PastedName.Skipped -> PasteRowStatus.Skipped
        },
    )
}
