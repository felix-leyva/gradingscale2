package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * One use of a rubric for a class. The roster ([students]) and [className] are read models joined by the DAO:
 * writes ignore them, because the class membership owns the roster (§5.5).
 */
@Serializable
data class Evaluation(
    val id: String,
    val rubricId: String,
    val name: String,
    val classId: String,
    val className: String = "",
    @Serializable(with = PersistentListSerializer::class)
    val students: PersistentList<RosterStudent> = persistentListOf(),
)
