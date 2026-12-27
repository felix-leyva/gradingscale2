package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RubricBodyMapper
import de.felixlf.gradingscale2.entities.sync.syncJson
import kotlinx.collections.immutable.toPersistentList

internal object SharedPayloadCodec {
    fun encode(content: SharedContent): String = when (content) {
        is SharedContent.Scale -> syncJson.encodeToString(ScalePayload.serializer(), ScalePayload(toBody(content.scale)))
        is SharedContent.RubricWithScale -> syncJson.encodeToString(
            RubricPayload.serializer(),
            RubricPayload(
                rubricId = content.rubric.id,
                rubric = RubricBodyMapper.toBody(content.rubric),
                gradeScale = toBody(content.scale),
                gradeScaleShareId = content.scaleShareId?.value,
            ),
        )
    }

    /** Null for a payload this app cannot read or must not use. */
    fun decode(type: SharedType, payload: String): SharedContent? = try {
        when (type) {
            SharedType.GradeScales -> decodeScale(payload)
            SharedType.Rubrics -> decodeRubric(payload)
        }.takeIf { SharedContentValidator.problem(it) == null }
    } catch (_: IllegalArgumentException) {
        // Also SerializationException, and what the models refuse.
        null
    }

    private fun decodeScale(payload: String): SharedContent =
        SharedContent.Scale(toScale(syncJson.decodeFromString(ScalePayload.serializer(), payload).gradeScale))

    private fun decodeRubric(payload: String): SharedContent {
        val decoded = syncJson.decodeFromString(RubricPayload.serializer(), payload)
        return SharedContent.RubricWithScale(
            rubric = RubricBodyMapper.toRubric(decoded.rubricId, decoded.rubric),
            scale = toScale(decoded.gradeScale),
            scaleShareId = decoded.gradeScaleShareId?.let(ShareId::parseOrNull),
        )
    }

    private fun toBody(scale: GradeScale) = SharedScaleBody(
        id = scale.id,
        name = scale.gradeScaleName,
        totalPoints = scale.totalPoints,
        grades = scale.grades.map { SharedGradeBody(it.uuid, it.namedGrade, it.percentage) },
    )

    private fun toScale(body: SharedScaleBody) = GradeScale(
        id = body.id,
        gradeScaleName = body.name,
        totalPoints = body.totalPoints,
        grades = body.grades.map { Grade(it.name, it.percentage, body.id, body.name, it.id) }.toPersistentList(),
    )
}
