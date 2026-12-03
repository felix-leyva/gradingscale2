package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * One use of a rubric for a class or group of students.
 */
@Serializable
data class Evaluation(
    val id: String,
    val rubricId: String,
    val name: String,
    val groupName: String = "",
    @Serializable(with = PersistentListSerializer::class)
    val students: PersistentList<Student> = persistentListOf(),
)
