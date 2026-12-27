package de.felixlf.gradingscale2.entities.daos.export

import de.felixlf.gradingscale2.ExportQueries
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun ExportQueries.readClassTables(): List<ExportTable> = listOf(
    readSchoolClasses(),
    readStudents(),
    readClassStudents(),
    readEvaluations(),
    readEvaluationStudents(),
    readCriterionGrades(),
)

private suspend fun ExportQueries.readSchoolClasses(): ExportTable =
    exportSchoolClass { id, name, archived, sortKey ->
        buildJsonObject {
            put("id", id)
            put("name", name)
            put("archived", archived)
            put("sort_key", sortKey)
        }
    }.asTable("school_class")

private suspend fun ExportQueries.readStudents(): ExportTable =
    exportStudent { id, name, sortKey ->
        buildJsonObject {
            put("id", id)
            put("name", name)
            put("sort_key", sortKey)
        }
    }.asTable("student")

private suspend fun ExportQueries.readClassStudents(): ExportTable =
    exportClassStudent { classId, studentId, position ->
        buildJsonObject {
            put("class_id", classId)
            put("student_id", studentId)
            put("position", position)
        }
    }.asTable("class_student")

private suspend fun ExportQueries.readEvaluations(): ExportTable =
    exportEvaluation { id, rubricId, name, classId, sortKey ->
        buildJsonObject {
            put("id", id)
            put("rubric_id", rubricId)
            put("name", name)
            put("class_id", classId)
            put("sort_key", sortKey)
        }
    }.asTable("evaluation")

private suspend fun ExportQueries.readEvaluationStudents(): ExportTable =
    exportEvaluationStudent { evaluationId, studentId, position, leftClass ->
        buildJsonObject {
            put("evaluation_id", evaluationId)
            put("student_id", studentId)
            put("position", position)
            put("left_class", leftClass)
        }
    }.asTable("evaluation_student")

private suspend fun ExportQueries.readCriterionGrades(): ExportTable =
    exportCriterionGrade { evaluationId, studentId, criterionId, levelKey, exactPercent ->
        buildJsonObject {
            put("evaluation_id", evaluationId)
            put("student_id", studentId)
            put("criterion_id", criterionId)
            put("level_key", levelKey)
            putReal("exact_percent", exactPercent)
        }
    }.asTable("criterion_grade")
