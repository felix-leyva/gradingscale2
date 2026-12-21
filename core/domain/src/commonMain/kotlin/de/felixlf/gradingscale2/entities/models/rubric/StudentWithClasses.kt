package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A stored student with every class they are in, A–Z by NameOrder, archived ones included and flagged. */
data class StudentWithClasses(
    val student: Student,
    val classes: ImmutableList<ClassRef>,
) {
    /** "Also in …", suggestions and Existing rows show active classes except the open one (canvas classesOf). */
    fun otherActiveClasses(classId: String): ImmutableList<ClassRef> =
        classes.filter { !it.archived && it.id != classId }.toImmutableList()
}
