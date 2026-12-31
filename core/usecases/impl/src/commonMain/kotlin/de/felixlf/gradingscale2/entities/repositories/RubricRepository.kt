package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Either
import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow

internal interface RubricRepository {
    val rubrics: SharedFlow<ImmutableList<Rubric>>

    fun getRubricById(id: String): Flow<Rubric?>

    suspend fun upsertRubric(rubric: Rubric): Option<String>

    /** The rules of [de.felixlf.gradingscale2.entities.daos.RubricDao.deleteRubric]. */
    suspend fun deleteRubric(rubricId: String): Either<DeleteRubricError, Unit>

    fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>>

    suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit>

    suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit>

    suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit>
}
