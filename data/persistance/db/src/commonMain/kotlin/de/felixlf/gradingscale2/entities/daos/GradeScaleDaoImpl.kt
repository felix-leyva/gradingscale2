package de.felixlf.gradingscale2.entities.daos

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.Option
import arrow.core.getOrElse
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class GradeScaleDaoImpl(
    private val gradeScaleQueries: GradeScaleQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: JoinGradeScaleMapper,
) : GradeScaleDao {
    override fun getGradeScaleById(id: String): Flow<GradeScale?> =
        gradeScaleQueries
            .getGradeScaleWithGrades(
                id = id,
                mapper = mapper::mapToJoinedGradeScaleWithGradeDao,
            ).asFlow()
            .mapToList(dispatcherProvider.io)
            .map { mapper.mapToGradeScale(it).firstOrNull() }

    override fun getGradeScales(): Flow<ImmutableList<GradeScale>> =
        gradeScaleQueries
            .getAllGradeScalesWithGrades(mapper::mapToJoinedGradeScaleWithGradeDao)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::mapToGradeScale)

    override suspend fun getStoredGradeScaleIds(): Option<ImmutableSet<String>> =
        withContext(dispatcherProvider.io) {
            Option.catch { gradeScaleQueries.getAllGradeScaleIds().awaitAsList().toImmutableSet() }
        }

    override suspend fun areBuiltInGradeScalesCreated(): Option<Boolean> =
        withContext(dispatcherProvider.io) {
            Option.catch { isFlagSet() }
        }

    override suspend fun createBuiltInGradeScales(scales: ImmutableList<GradeScale>): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                gradeScaleQueries.transaction {
                    if (!isFlagSet()) {
                        gradeScaleQueries.insertBuiltInGradeScales(scales)
                        gradeScaleQueries.markBuiltInScalesCreated()
                    }
                }
            }
        }

    private suspend fun isFlagSet(): Boolean = gradeScaleQueries.countBuiltInScalesCreated().awaitAsOne() > 0L

    override suspend fun upsertGradeScale(gradeScale: GradeScale): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                gradeScaleQueries.transactionWithResult {
                    val updatedRows = gradeScaleQueries.updateGradeScale(
                        grade_scale_name = gradeScale.gradeScaleName,
                        total_points = gradeScale.totalPoints,
                        id = gradeScale.id,
                    )
                    if (updatedRows == 0L) {
                        gradeScaleQueries.insertGradeScale(
                            id = gradeScale.id,
                            grade_scale_name = gradeScale.gradeScaleName,
                            total_points = gradeScale.totalPoints,
                        )
                    }
                    val keptUuids = gradeScale.sortedPointedGrades.map { it.uuid }
                    if (keptUuids.isEmpty()) {
                        gradeScaleQueries.deleteGradesByScaleId(gradeScale.id)
                    } else {
                        gradeScaleQueries.deleteGradesByScaleIdExcludingUuids(
                            scale_id = gradeScale.id,
                            uuid = keptUuids,
                        )
                    }
                    gradeScale.sortedPointedGrades.forEach { grade ->
                        gradeScaleQueries.updateOrInsertGrade(
                            uuid = grade.uuid,
                            namedGrade = grade.namedGrade,
                            percentage = grade.percentage,
                            scaleId = gradeScale.id,
                        )
                    }
                }
            }
        }

    override suspend fun restoreGradeScale(gradeScale: GradeScale): RestoreGradeScaleResult =
        withContext(dispatcherProvider.io) {
            Option.catch {
                gradeScaleQueries.transactionWithResult { insertIfFree(gradeScale) }
            }.getOrElse { RestoreGradeScaleResult.Failed }
        }

    private suspend fun insertIfFree(gradeScale: GradeScale): RestoreGradeScaleResult {
        val gradeIds = gradeScale.grades.map { it.uuid }
        val takenIds = gradeScaleQueries.countTakenScaleIds(gradeScale.id, gradeIds).awaitAsOne()
        if (takenIds > 0L) return RestoreGradeScaleResult.IdTaken
        gradeScaleQueries.insertGradeScale(gradeScale.id, gradeScale.gradeScaleName, gradeScale.totalPoints)
        gradeScale.grades.forEach { grade ->
            gradeScaleQueries.insertGrade(grade.uuid, grade.namedGrade, grade.percentage, gradeScale.id)
        }
        gradeScaleQueries.deleteLevelCopiesOfScale(gradeScale.id, gradeIds)
        return RestoreGradeScaleResult.Restored
    }

    override suspend fun deleteGradeScale(gradeScaleId: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                gradeScaleQueries.transactionWithResult {
                    gradeScaleQueries.deleteGradesByScaleId(gradeScaleId)
                    gradeScaleQueries.deleteGradeScaleById(gradeScaleId)
                }
            }.filter { deletedRows -> deletedRows > 0L }.map {}
        }
}
