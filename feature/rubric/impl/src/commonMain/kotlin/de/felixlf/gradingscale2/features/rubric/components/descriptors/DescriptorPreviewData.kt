package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** Canvas sample data (oral exam) for the descriptor previews: German 1–6, 4 custom levels and 16 points. */
internal object DescriptorPreviewData {
    private const val RUBRIC_ID = "preview-rubric"

    val oralExamCriteria: ImmutableList<Criterion> = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.3,
            subCriteria = persistentListOf(
                Criterion(id = "range", name = "Range", weight = 0.6),
                Criterion(id = "word-choice", name = "Word choice", weight = 0.4),
            ),
        ),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.4,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.25),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
                Criterion(id = "structure", name = "", weight = 0.25),
            ),
        ),
        Criterion(id = "execution", name = "Execution", weight = 0.3),
    )

    val germanLevels: ImmutableList<RubricLevel> = Levels.forGradeScale(
        gradeScaleOf(
            id = "de",
            percentagesByName = mapOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.3, "6" to 0.0),
        ),
    )

    val customLevels: ImmutableList<RubricLevel> = Levels.forCustomLevels(
        persistentListOf(
            CustomLevel(id = "excellent", name = "Excellent", startPercent = 0.85),
            CustomLevel(id = "good", name = "Good", startPercent = 0.65),
            CustomLevel(id = "satisfactory", name = "Satisfactory", startPercent = 0.45),
            CustomLevel(id = "needs-work", name = "Needs work", startPercent = 0.0),
        ),
    )

    val pointsLevels: ImmutableList<RubricLevel> = Levels.forGradeScale(
        gradeScaleOf(
            id = "points",
            percentagesByName = listOf(0.95, 0.9, 0.85, 0.8, 0.75, 0.7, 0.65, 0.6, 0.55, 0.5, 0.45, 0.4, 0.33, 0.27, 0.2, 0.0)
                .withIndex()
                .associate { (index, percentage) -> "${15 - index}" to percentage },
        ),
    )

    val germanModel: DescriptorEditorModel = modelFor(germanLevels)
    val customModel: DescriptorEditorModel = modelFor(customLevels)
    val pointsModel: DescriptorEditorModel = modelFor(pointsLevels)

    /** Accents is the canvas' focused/open row; Word choice is complete, the rest mixed. */
    const val ACCENTS_ID: String = "accents"

    fun descriptorsFor(levels: ImmutableList<RubricLevel>): ImmutableList<Descriptor> =
        (completeRow("word-choice", levels) + partialRow("accents", levels) + partialRow("range", levels.take(1)))
            .toImmutableList()

    private fun modelFor(levels: ImmutableList<RubricLevel>): DescriptorEditorModel =
        DescriptorEditorModelBuilder.build(oralExamCriteria, levels, descriptorsFor(levels))

    private fun completeRow(criterionId: String, levels: List<RubricLevel>): List<Descriptor> = levels.map { level ->
        Descriptor(RUBRIC_ID, criterionId, level.key, "Chooses precise words for “${level.name}” work.")
    }

    private fun partialRow(criterionId: String, levels: List<RubricLevel>): List<Descriptor> =
        levels.filterIndexed { index, _ -> index % 3 != 2 }.map { level ->
            Descriptor(RUBRIC_ID, criterionId, level.key, "Accents placed as expected for ${level.name}; few slips.")
        }

    private fun gradeScaleOf(id: String, percentagesByName: Map<String, Double>): GradeScale = GradeScale(
        id = id,
        gradeScaleName = id,
        totalPoints = 100.0,
        grades = percentagesByName.map { (name, percentage) ->
            Grade(namedGrade = name, percentage = percentage, idOfGradeScale = id, nameOfScale = id, uuid = "$id-$name")
        }.toPersistentList(),
    )
}
