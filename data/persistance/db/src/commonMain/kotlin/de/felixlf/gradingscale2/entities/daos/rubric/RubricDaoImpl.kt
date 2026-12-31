package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.Either
import arrow.core.Option
import arrow.core.Some
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.raise.option
import arrow.core.right
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator
import de.felixlf.gradingscale2.entities.sync.store.SyncTraces
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class RubricDaoImpl(
    private val rubricQueries: RubricQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: RubricDbMapper,
    private val syncExecutor: RubricSyncExecutor,
    private val referenceValidator: RubricSqlReferenceValidator,
    private val syncTraces: SyncTraces,
) : RubricDao {
    override fun getRubrics(): Flow<ImmutableList<Rubric>> =
        rubricQueries.observeRubricTables()
            .asFlow()
            .map {
                rubricQueries.transactionWithResult {
                    val rubrics = rubricQueries.selectAllRubrics().awaitAsList()
                    val criteria = rubricQueries.selectAllCriteria().awaitAsList()
                    val customLevels = rubricQueries.selectAllCustomLevels().awaitAsList()
                    val descriptors = rubricQueries.selectAllDescriptors().awaitAsList()
                    mapper.toRubrics(
                        rubrics = rubrics,
                        criteria = criteria,
                        customLevels = customLevels,
                        descriptors = descriptors,
                    )
                }
            }
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getRubricById(id: String): Flow<Rubric?> =
        rubricQueries.observeRubricTables()
            .asFlow()
            .map {
                rubricQueries.transactionWithResult {
                    val rubric = rubricQueries.selectRubricById(id).awaitAsOneOrNull()
                        ?: return@transactionWithResult null
                    val criteria = rubricQueries.selectCriteriaByRubricId(id).awaitAsList()
                    val customLevels = rubricQueries.selectCustomLevelsByRubricId(id).awaitAsList()
                    val descriptors = rubricQueries.selectDescriptorsByRubricId(id).awaitAsList()
                    mapper.toRubric(
                        rubric = rubric,
                        criteria = criteria,
                        customLevels = customLevels,
                        descriptors = descriptors,
                    ).getOrNull()
                }
            }
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override suspend fun upsertRubric(rubric: Rubric): Option<Unit> =
        withContext(dispatcherProvider.io) {
            option {
                ensure(RubricStructureValidator.isValid(rubric))
                Option.catch { syncExecutor.upsertRubric(rubric) }.bind()
            }
        }

    override suspend fun deleteRubric(rubricId: String): Either<DeleteRubricError, Unit> =
        withContext(dispatcherProvider.io) {
            Either.catch { rubricQueries.transactionWithResult { removeUnusedRubric(rubricId) } }
                .getOrElse { DeleteRubricError.WriteFailed.left() }
        }

    override fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>> =
        rubricQueries.selectDescriptorsByRubricId(rubricId)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map { rows -> rows.map(mapper::toDescriptor).toImmutableList() }
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit> =
        upsertDescriptors(listOf(descriptor))

    override suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit> {
        if (descriptors.isEmpty()) return Some(Unit)
        return withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.transactionWithResult {
                    if (!targetsLeafCriteriaOnly(descriptors)) rollback(false)
                    descriptors.forEach { descriptor ->
                        rubricQueries.upsertDescriptor(
                            rubric_id = descriptor.rubricId,
                            criterion_id = descriptor.criterionId,
                            level_key = descriptor.levelKey,
                            text = descriptor.text,
                        )
                    }
                    true
                }
            }.filter { written -> written }.map {}
        }
    }

    override suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.deleteDescriptorsForCriterion(
                    rubric_id = rubricId,
                    criterion_id = criterionId,
                )
                Unit
            }
        }

    private suspend fun removeUnusedRubric(rubricId: String): Either<DeleteRubricError, Unit> {
        val evaluationCount = rubricQueries.countEvaluationsForRubric(rubricId).awaitAsOne()
        if (evaluationCount > 0L) return DeleteRubricError.UsedByEvaluations(evaluationCount.toInt()).left()
        syncExecutor.removeRubric(rubricId)
        syncTraces.removeWithoutOwner()
        return Unit.right()
    }

    private suspend fun targetsLeafCriteriaOnly(descriptors: List<Descriptor>): Boolean =
        descriptors.all { referenceValidator.isLeafCriterionOfRubric(it.rubricId, it.criterionId) }
}
