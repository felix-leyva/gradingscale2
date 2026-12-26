package de.felixlf.gradingscale2.entities.daos

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.damaged.DamagedDataReporter
import de.felixlf.gradingscale2.damaged.buildOrReport
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList

internal class JoinGradeScaleMapper(
    private val reporter: DamagedDataReporter,
) {
    fun mapToJoinedGradeScaleWithGradeDao(
        gradeScaleId: String,
        gradeScaleName: String,
        totalPoints: Double,
        gradeUuid: String?,
        namedGrade: String?,
        percentage: Double?,
        scaleId: String?,
    ): JoinedGradeScaleWithGradeDao =
        JoinedGradeScaleWithGradeDao(
            gradeScaleId = gradeScaleId,
            gradeScaleName = gradeScaleName,
            totalPoints = totalPoints,
            gradeUuid = gradeUuid,
            namedGrade = namedGrade,
            percentage = percentage,
            scaleId = scaleId,
        )

    /** A scale with one bad value is left out as a whole: without that grade it would grade differently. */
    fun mapToGradeScale(joinedGradesAndScales: List<JoinedGradeScaleWithGradeDao>): ImmutableList<GradeScale> =
        joinedGradesAndScales
            .groupBy { it.gradeScaleId }
            .mapNotNull { (gradeScaleId, rows) ->
                reporter.buildOrReport(DamagedDataKind.GRADE_SCALE, gradeScaleId) { toGradeScale(rows) }.getOrNull()
            }.toPersistentList()

    private fun toGradeScale(rows: List<JoinedGradeScaleWithGradeDao>): GradeScale {
        val firstRow = rows.first()
        val gradesList =
            rows
                .mapNotNull { row ->
                    val uuid = row.gradeUuid ?: return@mapNotNull null
                    val namedGrade = row.namedGrade ?: return@mapNotNull null
                    val percentage = row.percentage ?: return@mapNotNull null
                    Grade(
                        namedGrade = namedGrade,
                        percentage = percentage,
                        idOfGradeScale = row.scaleId ?: row.gradeScaleId,
                        nameOfScale = row.gradeScaleName,
                        uuid = uuid,
                    )
                }.toPersistentList()
        return GradeScale(
            id = firstRow.gradeScaleId,
            gradeScaleName = firstRow.gradeScaleName,
            totalPoints = firstRow.totalPoints,
            grades = gradesList,
        )
    }
}
