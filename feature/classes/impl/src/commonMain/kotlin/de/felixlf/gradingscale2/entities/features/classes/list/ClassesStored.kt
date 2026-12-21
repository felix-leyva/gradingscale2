package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList

/** The stored inputs, kept as a stateIn flow so commands read them synchronously instead of the lagging uiState. */
internal data class ClassesStored(
    val classes: ImmutableList<ClassSummary>,
    val students: ImmutableList<StudentWithClasses>,
)
