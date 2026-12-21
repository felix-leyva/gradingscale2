package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap

/** Every class after the assignment (existing first, then the new ones) and the class chosen per legacy evaluation. */
internal data class LegacyClassAssignmentResult(
    val classes: PersistentList<SchoolClass>,
    val classIdByEvaluationId: PersistentMap<String, String>,
)
