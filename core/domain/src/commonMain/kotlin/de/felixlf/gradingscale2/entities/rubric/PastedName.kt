package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses

/** One parsed line of a paste. [index] = position in StudentNameParser output, the key of the override set. */
sealed interface PastedName {
    val index: Int
    val name: String

    /** Creates a new student. [hasSameNameStudent]: a free stored student has this name, so "Same person" is offered. */
    data class New(override val index: Int, override val name: String, val hasSameNameStudent: Boolean) : PastedName

    /** Reuses [student] (not in the class); the row offers "Different person?". */
    data class Existing(override val index: Int, override val name: String, val student: StudentWithClasses) : PastedName

    /** Someone with this name is already in the class; nothing is added and no toggle is offered. */
    data class Skipped(override val index: Int, override val name: String) : PastedName
}
