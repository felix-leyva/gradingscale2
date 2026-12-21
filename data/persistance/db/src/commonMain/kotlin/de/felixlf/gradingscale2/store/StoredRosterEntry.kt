package de.felixlf.gradingscale2.store

import kotlinx.serialization.Serializable

/** One roster line by id; list order is the roster position. leftClass mirrors evaluation_student.left_class. */
@Serializable
internal data class StoredRosterEntry(
    val studentId: String,
    val leftClass: Boolean = false,
)
