package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Normalized evaluation: student and class names live in RubricStoreData.students / classes, so a rename is one write.
 * [groupName] and [students] are the pre-classes (v1) fields: they are only read by RubricStoreMigration and never
 * written again (EncodeDefault.NEVER keeps them out of the v2 JSON once cleared).
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class StoredEvaluation(
    val id: String,
    val rubricId: String,
    val name: String,
    val classId: String = "",
    @Serializable(with = PersistentListSerializer::class)
    val roster: PersistentList<StoredRosterEntry> = persistentListOf(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val groupName: String = "",
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = PersistentListSerializer::class)
    val students: PersistentList<Student> = persistentListOf(),
)
