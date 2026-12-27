package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** The `v` object of a row, per collection. */
internal object SyncContentCodec {
    fun encode(item: SyncItem): JsonObject = when (item) {
        is SyncItem.Rubric -> {
            val body = syncJson.encodeToString(RubricBody.serializer(), RubricBodyMapper.toBody(item.rubric))
            json(RubricContent.serializer(), RubricContent(item.rubric.id, body, item.sortKey, item.sourceShareId))
        }
        is SyncItem.GradeScale -> json(SyncItem.GradeScale.serializer(), item)
        is SyncItem.Grade -> json(SyncItem.Grade.serializer(), item)
        is SyncItem.SchoolClass -> json(SyncItem.SchoolClass.serializer(), item)
        is SyncItem.Student -> json(SyncItem.Student.serializer(), item)
        is SyncItem.ClassMember -> json(SyncItem.ClassMember.serializer(), item)
        is SyncItem.Evaluation -> json(SyncItem.Evaluation.serializer(), item)
        is SyncItem.RosterRow -> json(SyncItem.RosterRow.serializer(), item)
        is SyncItem.CriterionGrade -> json(SyncItem.CriterionGrade.serializer(), item)
    }

    /** Like [encode], but with the rubric body as a tree: its string form prints numbers differently per platform. */
    fun tree(item: SyncItem): JsonObject = when (item) {
        is SyncItem.Rubric -> JsonObject(
            encode(item) + ("body" to json(RubricBody.serializer(), RubricBodyMapper.toBody(item.rubric))),
        )
        else -> encode(item)
    }

    /** Throws `IllegalArgumentException` (`SerializationException` for a wrong shape); [SyncRowDecoder] catches both. */
    fun decode(collection: SyncCollectionType, content: JsonObject): SyncItem = when (collection) {
        SyncCollectionType.Rubrics -> decodeRubric(content)
        SyncCollectionType.GradeScales -> value(SyncItem.GradeScale.serializer(), content)
        SyncCollectionType.Grades -> value(SyncItem.Grade.serializer(), content)
        SyncCollectionType.Classes -> value(SyncItem.SchoolClass.serializer(), content)
        SyncCollectionType.Students -> value(SyncItem.Student.serializer(), content)
        SyncCollectionType.ClassMembers -> value(SyncItem.ClassMember.serializer(), content)
        SyncCollectionType.Evaluations -> value(SyncItem.Evaluation.serializer(), content)
        SyncCollectionType.RosterRows -> value(SyncItem.RosterRow.serializer(), content)
        SyncCollectionType.CriterionGrades -> value(SyncItem.CriterionGrade.serializer(), content)
    }

    private fun decodeRubric(content: JsonObject): SyncItem.Rubric {
        val rubric = value(RubricContent.serializer(), content)
        val body = syncJson.decodeFromString(RubricBody.serializer(), rubric.body)
        return SyncItem.Rubric(RubricBodyMapper.toRubric(rubric.id, body), rubric.sortKey, rubric.sourceShareId)
    }

    private fun <T> json(serializer: KSerializer<T>, value: T): JsonObject =
        syncJson.encodeToJsonElement(serializer, value).jsonObject

    private fun <T> value(serializer: KSerializer<T>, content: JsonObject): T =
        syncJson.decodeFromJsonElement(serializer, content)
}
