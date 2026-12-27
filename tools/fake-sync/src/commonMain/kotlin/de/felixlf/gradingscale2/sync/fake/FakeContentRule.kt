package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The rule of `rows/{key}/v`: which fields a collection needs, and the type and size of each field. */
internal object FakeContentRule {
    private const val TEXT_LIMIT = 1_000
    private const val BODY_LIMIT = 1_000_000

    private val required = mapOf(
        "gradeScales" to setOf("id", "name", "totalPoints", "sortKey"),
        "grades" to setOf("id", "name", "percentage", "scaleId", "sortKey"),
        "rubrics" to setOf("id", "body", "sortKey"),
        "classes" to setOf("id", "name", "archived", "sortKey"),
        "students" to setOf("id", "name", "sortKey"),
        "classMembers" to setOf("classId", "studentId", "position"),
        "evaluations" to setOf("id", "rubricId", "name", "classId", "sortKey"),
        "rosterRows" to setOf("evaluationId", "studentId", "position", "leftClass"),
        "criterionGrades" to setOf("evaluationId", "studentId", "criterionId", "levelKey"),
    )

    private val texts = setOf(
        "id", "name", "scaleId", "classId", "studentId", "evaluationId", "rubricId", "criterionId", "levelKey",
        "sourceShareId",
    )

    fun allows(collection: String, content: JsonElement): Boolean {
        val fields = content as? JsonObject ?: return false
        val needed = required[collection] ?: return false
        return fields.keys.containsAll(needed) && fields.all { (name, value) -> isValid(collection, name, value) }
    }

    private fun isValid(collection: String, field: String, value: JsonElement): Boolean = when (field) {
        in texts -> FakeValues.isText(value, TEXT_LIMIT)
        "body" -> collection == "rubrics" && FakeValues.isText(value, BODY_LIMIT)
        "totalPoints" -> FakeValues.double(value).let { it != null && it > 0.0 }
        "percentage", "exactPercent" -> FakeValues.double(value).let { it != null && it in 0.0..1.0 }
        "position", "sortKey" -> FakeValues.isWhole(value)
        "archived", "leftClass" -> FakeValues.isBoolean(value)
        else -> FakeValues.double(value) != null || FakeValues.isBoolean(value) || FakeValues.isText(value, TEXT_LIMIT)
    }
}
