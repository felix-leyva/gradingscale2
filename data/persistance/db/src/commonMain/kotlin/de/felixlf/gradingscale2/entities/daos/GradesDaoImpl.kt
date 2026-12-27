package de.felixlf.gradingscale2.entities.daos

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import arrow.core.Option
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class GradesDaoImpl(
    private val gradeScaleQueries: GradeScaleQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: GradeMapper,
) : GradesDao {
    override fun getAllGradesFromGradeScale(gradeScaleId: String): Flow<List<Grade>> {
        return gradeScaleQueries.getAllGradesByGradeScaleId(gradeScaleId, mapper::mapToGrade).asFlow()
            .mapToList(dispatcherProvider.io)
            .map { grades -> grades.mapNotNull { it.getOrNull() } }
            .flowOn(dispatcherProvider.io)
    }

    override fun getGradeById(gradeId: String): Flow<Grade?> {
        return gradeScaleQueries.getGradeByUuid(gradeId, mapper::mapToGrade).asFlow()
            .mapToOneOrNull(dispatcherProvider.io)
            .map { grade -> grade?.getOrNull() }
    }

    override suspend fun upsertGrade(grade: Grade): Option<Long> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                gradeScaleQueries.transactionWithResult {
                    gradeScaleQueries.updateOrInsertGrade(
                        uuid = grade.uuid,
                        namedGrade = grade.namedGrade,
                        percentage = grade.percentage,
                        scaleId = grade.idOfGradeScale,
                    )
                }
            }
        }

    override suspend fun deleteGrade(gradeId: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                gradeScaleQueries.deleteGradesByUuid(gradeId)
            }.filter { deletedRows -> deletedRows > 0L }.map {}
        }
}
