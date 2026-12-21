package de.felixlf.gradingscale2.entities.models.rubric

/** A roster row of a deleted student; leftClass rows exist only because of grades (§5.5). */
data class DeletedRosterEntry(
    val evaluationId: String,
    val leftClass: Boolean,
)
