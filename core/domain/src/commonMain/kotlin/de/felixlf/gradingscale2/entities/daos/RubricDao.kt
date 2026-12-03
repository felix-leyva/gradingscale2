package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

interface RubricDao {
    fun getRubrics(): Flow<ImmutableList<Rubric>>

    fun getRubricById(id: String): Flow<Rubric?>

    suspend fun upsertRubric(rubric: Rubric): Option<Unit>

    suspend fun deleteRubric(rubricId: String): Option<Unit>

    fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>>

    suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit>

    suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit>

    suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit>
}
