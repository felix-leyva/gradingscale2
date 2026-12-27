package de.felixlf.gradingscale2.entities.daos.export

import de.felixlf.gradingscale2.ExportQueries
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun ExportQueries.readScaleTables(): List<ExportTable> = listOf(
    readGradeScales(),
    readGrades(),
    readWeightedGrades(),
)

private suspend fun ExportQueries.readGradeScales(): ExportTable =
    exportGradeScale { id, gradeScaleName, totalPoints, sortKey, sourceShareId ->
        buildJsonObject {
            put("id", id)
            put("grade_scale_name", gradeScaleName)
            putReal("total_points", totalPoints)
            put("sort_key", sortKey)
            put("source_share_id", sourceShareId)
        }
    }.asTable("grade_scale")

private suspend fun ExportQueries.readGrades(): ExportTable =
    exportGrade { uuid, namedGrade, percentage, scaleId, sortKey ->
        buildJsonObject {
            put("uuid", uuid)
            put("named_grade", namedGrade)
            putReal("percentage", percentage)
            put("scale_id", scaleId)
            put("sort_key", sortKey)
        }
    }.asTable("grade")

private suspend fun ExportQueries.readWeightedGrades(): ExportTable =
    exportWeightedGrade { id, percentage, weight ->
        buildJsonObject {
            put("id", id)
            putReal("percentage", percentage)
            putReal("weight", weight)
        }
    }.asTable("weighted_grade")
