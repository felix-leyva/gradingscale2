package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.PersistentList

/** All students and classes after matching (new students appended in creation order) plus every legacy roster line. */
internal data class LegacyStudentMatchingResult(
    val students: PersistentList<Student>,
    val classes: PersistentList<SchoolClass>,
    val entries: PersistentList<MatchedRosterEntry>,
)
