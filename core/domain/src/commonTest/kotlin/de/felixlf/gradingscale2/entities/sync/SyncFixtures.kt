package de.felixlf.gradingscale2.entities.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** One item per collection, plus the variations that are easy to lose on the way to the server and back. */
internal object SyncFixtures {
    val gradeScale = SyncItem.GradeScale(
        id = "de-1-6",
        name = "Deutschland 1–6",
        totalPoints = 100.0,
        sortKey = 1,
        sourceShareId = "share-1",
    )
    val grade = SyncItem.Grade(id = "g-1", name = "1", percentage = 0.875, scaleId = "de-1-6", sortKey = 2)
    val schoolClass = SyncItem.SchoolClass(id = "class-e1", name = "9b", archived = false, sortKey = 1_782_400_000_000)
    val student = SyncItem.Student(id = "e1/s0", name = "Ada Example", sortKey = 1_782_400_000_001)
    val classMember = SyncItem.ClassMember(classId = "class-e1", studentId = "e1/s0", position = 0)
    val evaluation = SyncItem.Evaluation(
        id = "e1",
        rubricId = "r-1",
        name = "Oral exam, May",
        classId = "class-e1",
        sortKey = 1_782_400_000_002,
    )
    val rosterRow = SyncItem.RosterRow(evaluationId = "e1", studentId = "e1/s0", position = 3, leftClass = true)
    val criterionGrade =
        SyncItem.CriterionGrade(evaluationId = "e1", studentId = "e1/s0", criterionId = "c-range", levelKey = "cl-1", exactPercent = 0.81)

    /** Already in the form that is written: leaf descriptors, sorted. */
    val rubric = Rubric(
        id = "r-1",
        name = "Oral exam",
        subject = "English",
        gradeScaleId = "de-1-6",
        levelMode = LevelMode.Custom(
            persistentListOf(CustomLevel("cl-1", "Excellent", 0.8), CustomLevel("cl-2", "Not yet", 0.0)),
        ),
        criteria = persistentListOf(
            Criterion("c-exec", "Execution", 0.4),
            Criterion(
                id = "c-vocab",
                name = "Vocabulary",
                weight = 0.6,
                subCriteria = persistentListOf(Criterion("c-range", "Range", 0.25), Criterion("c-choice", "Choice", 0.75)),
            ),
        ),
        descriptors = persistentListOf(
            Descriptor("r-1", "c-exec", "cl-1", "Fluent"),
            Descriptor("r-1", "c-range", "cl-1", "Wide \"range\"\nof words"),
            Descriptor("r-1", "c-range", "cl-2", ""),
        ),
    )

    val rubricOfDeletedScale = rubric.copy(
        id = "r-2",
        subject = null,
        levelMode = LevelMode.OnePerGrade,
        descriptors = persistentListOf(),
        isDraft = true,
        deletedScaleLevels = persistentListOf(CustomLevel("grade-1", "1", 0.875), CustomLevel("grade-2", "2", 0.0)),
    )

    fun rubricItem(content: Rubric = rubric, sourceShareId: String? = "share-2") =
        SyncItem.Rubric(content, sortKey = 1_782_400_000_003, sourceShareId = sourceShareId)

    val allItems: List<SyncItem> = listOf(
        gradeScale,
        grade,
        rubricItem(),
        schoolClass,
        student,
        classMember,
        evaluation,
        rosterRow,
        criterionGrade,
    )

    val variations: List<SyncItem> = listOf(
        rubricItem(rubricOfDeletedScale, sourceShareId = null),
        rubricItem(rubric.copy(id = "", name = "", subject = "", criteria = persistentListOf(), descriptors = persistentListOf())),
        schoolClass.copy(archived = true, name = ""),
        rosterRow.copy(leftClass = false, position = 0),
        criterionGrade.copy(exactPercent = null, levelKey = ""),
        criterionGrade.copy(exactPercent = 0.0),
        grade.copy(percentage = 0.8099999999999999, sortKey = 0),
        gradeScale.copy(sourceShareId = null),
        gradeScale.copy(sourceShareId = ""),
        student.copy(id = "", name = "Zoë ~ !"),
    )

    fun encoded(item: SyncItem): WireRow = SyncRowEncoder.encode(item).getOrElse { error("not encodable: $it") }

    /** What the server gives back: the write's fields are there, `null` ones are not. */
    fun serverRow(row: WireRow, extra: Map<String, JsonPrimitive> = emptyMap()): JsonObject = JsonObject(
        mapOf("rev" to JsonPrimitive(1), "updatedAt" to JsonPrimitive(1_782_500_000_000), "by" to JsonPrimitive("device-1")) +
            row.fields.filterValues { it !is JsonNull } +
            extra,
    )
}
