package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList

/** What the database holds for the screen: every student A–Z, every class (for counts and "Add to a class"), the open one. */
internal data class AllStudentsStored(
    val students: ImmutableList<StudentWithClasses>,
    val classes: ImmutableList<ClassSummary>,
    val selected: SelectedStudentStored,
)
