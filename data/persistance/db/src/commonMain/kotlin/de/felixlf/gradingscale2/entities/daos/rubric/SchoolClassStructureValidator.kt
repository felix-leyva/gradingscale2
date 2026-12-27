package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student

/**
 * Identity checks of the class and student writes: student ids key memberships, rosters and grades, so blank or
 * duplicated ids would make them ambiguous. New students must be members of the class they are created for, or the
 * "create all or nothing" write would leave orphans that no class shows.
 */
internal object SchoolClassStructureValidator {
    fun isValid(schoolClass: SchoolClass, newStudents: Collection<Student> = emptyList()): Boolean {
        val newIds = newStudents.map { it.id }
        return schoolClass.id.isNotBlank() &&
            hasUniqueNonBlankIds(schoolClass.studentIds) &&
            hasUniqueNonBlankIds(newIds) &&
            schoolClass.studentIds.containsAll(newIds)
    }

    /** [SchoolClassDao.addMembers]: the same rules for the ids that are added to a stored class. */
    fun isValidAddition(studentIds: Collection<String>, newStudents: Collection<Student>): Boolean {
        val newIds = newStudents.map { it.id }
        return hasUniqueNonBlankIds(studentIds) && hasUniqueNonBlankIds(newIds) && studentIds.containsAll(newIds)
    }

    fun hasUniqueNonBlankIds(ids: Collection<String>): Boolean = ids.none { it.isBlank() } && ids.toSet().size == ids.size
}
