package de.felixlf.gradingscale2.entities.daos

import arrow.core.Either
import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

interface RubricDao {
    fun getRubrics(): Flow<ImmutableList<Rubric>>

    fun getRubricById(id: String): Flow<Rubric?>

    suspend fun upsertRubric(rubric: Rubric): Option<Unit>

    /**
     * Refused while an evaluation uses the rubric. Counted in the deleting transaction, because one can arrive (sync) between
     * question and answer. Right = it is not stored any more, also if it was gone before: a deletion from another device must
     * not look like a failure. A tombstone from sync does not come here: it takes the evaluations along.
     */
    suspend fun deleteRubric(rubricId: String): Either<DeleteRubricError, Unit>

    fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>>

    suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit>

    suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit>

    suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit>
}
