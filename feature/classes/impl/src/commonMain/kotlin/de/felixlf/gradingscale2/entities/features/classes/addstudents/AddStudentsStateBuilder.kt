package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList

/** Pure: null while the window is closed, so the screen hosts it only when the state says so. */
internal object AddStudentsStateBuilder {
    fun of(
        schoolClass: SchoolClass,
        students: ImmutableList<StudentWithClasses>,
        classes: ImmutableList<ClassSummary>,
        className: String,
        draft: AddStudentsDraft,
    ): AddStudentsState? = if (!draft.isOpen) {
        null
    } else {
        AddStudentsState(
            tab = draft.tab,
            className = className,
            memberCount = schoolClass.studentIds.size,
            paste = PastePreviewBuilder.of(schoolClass, students, draft),
            otherClasses = OtherClassesPickerBuilder.of(schoolClass, students, classes, draft),
            isAdding = draft.isAdding,
            hasFailed = draft.hasFailed,
        )
    }
}
