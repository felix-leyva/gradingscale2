package de.felixlf.gradingscale2.entities.sync.store

import kotlinx.collections.immutable.ImmutableSet

/**
 * What the tables say about a stored rubric. Also of a damaged one, which has no
 * [de.felixlf.gradingscale2.entities.sync.SyncItem]: its scale must stay, and only the tables tell which of its grades
 * are stale.
 */
class StoredRubric(
    val id: String,
    val gradeScaleId: String,
    /** The criteria of the `criterion` table without a child. A grade of another criterion can never be written. */
    val leafCriterionIds: ImmutableSet<String>,
)
