package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import kotlinx.collections.immutable.toImmutableList

/** Pure: the open class never counts, so a student in 9b and an archived class reads "Only in 8b" from 9b. */
internal object StudentClassesLineBuilder {
    fun of(student: StudentWithClasses, openClassId: String): StudentClassesLine {
        val active = student.otherActiveClasses(openClassId)
        if (active.isNotEmpty()) return StudentClassesLine.Active(active.map { it.name }.toImmutableList())
        val archived = student.classes.filter { it.archived && it.id != openClassId }
        return if (archived.isNotEmpty()) {
            StudentClassesLine.OnlyArchived(archived.map { it.name }.toImmutableList())
        } else {
            StudentClassesLine.None
        }
    }
}
