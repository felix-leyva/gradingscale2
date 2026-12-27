package de.felixlf.gradingscale2.entities.daos.export

import de.felixlf.gradingscale2.ExportQueries
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun ExportQueries.readRubricTables(): List<ExportTable> = listOf(
    readRubrics(),
    readCriteria(),
    readCustomLevels(),
    readDescriptors(),
)

private suspend fun ExportQueries.readRubrics(): ExportTable =
    exportRubric { id, name, subject, gradeScaleId, levelModeType, isDraft, sortKey, sourceShareId ->
        buildJsonObject {
            put("id", id)
            put("name", name)
            put("subject", subject)
            put("grade_scale_id", gradeScaleId)
            put("level_mode_type", levelModeType)
            put("is_draft", isDraft)
            put("sort_key", sortKey)
            put("source_share_id", sourceShareId)
        }
    }.asTable("rubric")

private suspend fun ExportQueries.readCriteria(): ExportTable =
    exportCriterion { id, rubricId, parentId, name, weight, position ->
        buildJsonObject {
            put("id", id)
            put("rubric_id", rubricId)
            put("parent_id", parentId)
            put("name", name)
            putReal("weight", weight)
            put("position", position)
        }
    }.asTable("criterion")

private suspend fun ExportQueries.readCustomLevels(): ExportTable =
    exportCustomLevel { rubricId, id, name, startPercent, position ->
        buildJsonObject {
            put("rubric_id", rubricId)
            put("id", id)
            put("name", name)
            putReal("start_percent", startPercent)
            put("position", position)
        }
    }.asTable("custom_level")

private suspend fun ExportQueries.readDescriptors(): ExportTable =
    exportDescriptor { rubricId, criterionId, levelKey, text ->
        buildJsonObject {
            put("rubric_id", rubricId)
            put("criterion_id", criterionId)
            put("level_key", levelKey)
            put("text", text)
        }
    }.asTable("descriptor")
