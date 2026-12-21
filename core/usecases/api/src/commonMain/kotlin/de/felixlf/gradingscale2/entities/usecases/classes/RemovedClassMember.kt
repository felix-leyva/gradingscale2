package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.Student

/** The Undo payload of a removal (OQ-12 B: no position, members are shown A–Z). */
data class RemovedClassMember(
    val classId: String,
    val student: Student,
)
