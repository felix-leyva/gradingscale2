package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses

/** What Enter in "Add a student" does; the UI turns it into AddClassMembersUseCase or the "Already in 9b." hint. */
sealed interface QuickAddAction {
    /** Blank field: nothing happens. */
    data object Blank : QuickAddAction

    /** A member has exactly this name (trimmed, case-insensitive): nothing is added (§7). Wins over AddExisting (OQ-4). */
    data class AlreadyInClass(val member: Student) : QuickAddAction

    /** A stored non-member has exactly this name: the first one in NameOrder, the same one the hint names. */
    data class AddExisting(val student: StudentWithClasses) : QuickAddAction

    /** Nobody has this name: create a student with the trimmed text. */
    data class AddNew(val name: String) : QuickAddAction
}
