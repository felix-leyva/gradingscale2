package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * A reusable, named group of students. Membership only links ids, so copying a class or adding a student never
 * duplicates Student records (§5.2). Blank names are allowed and only marked in the UI (§5.6). [studentIds] keeps the
 * order of the last write in both backends; screens sort A–Z themselves.
 */
@Serializable
data class SchoolClass(
    val id: String,
    val name: String,
    val archived: Boolean = false,
    @Serializable(with = PersistentListSerializer::class)
    val studentIds: PersistentList<String> = persistentListOf(),
)
