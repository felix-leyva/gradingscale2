package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Either
import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn

internal class RubricRepositoryImpl(
    private val rubricDao: RubricDao,
    scopeFactory: RepositoryScopeFactory,
) : RubricRepository {
    private val scope = scopeFactory("RubricRepositoryImpl")

    override val rubrics: SharedFlow<ImmutableList<Rubric>> =
        rubricDao.getRubrics()
            .retryTransientErrors("rubrics")
            .shareIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(
                    stopTimeoutMillis = 5_000L,
                    replayExpirationMillis = 0,
                ),
                replay = 1,
            )

    override fun getRubricById(id: String): Flow<Rubric?> =
        rubricDao.getRubricById(id)
            .retryTransientErrors("rubric $id")
            .distinctUntilChanged()

    override suspend fun upsertRubric(rubric: Rubric): Option<String> = option {
        rubricDao.upsertRubric(rubric).bind()
        rubric.id
    }

    override suspend fun deleteRubric(rubricId: String): Either<DeleteRubricError, Unit> =
        rubricDao.deleteRubric(rubricId)

    override fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>> =
        rubricDao.getDescriptorsForRubric(rubricId)
            .retryTransientErrors("descriptors $rubricId")
            .distinctUntilChanged()

    override suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit> =
        rubricDao.upsertDescriptor(descriptor)

    override suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit> =
        rubricDao.upsertDescriptors(descriptors)

    override suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit> = rubricDao.deleteDescriptorsForCriterion(rubricId, criterionId)
}
