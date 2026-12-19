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

internal object DescriptorTestFixtures {
    const val RUBRIC_ID = "rubric-1"

    /** Canvas oral exam: Vocabulary › Range, Word choice; Grammar › Accents, Conjugation, Sentence structure; Execution. */
    val oralExam: ImmutableList<Criterion> = persistentListOf(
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
                Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
            ),
        ),
        Criterion(id = "execution", name = "Execution", weight = 0.3),
    )

    /** German 1–6 shape from grade_in_scale.json (thresholds 0.92/0.81/0.67/0.50/0.30/0.0). */
    val germanScale: GradeScale = gradeScaleOf(
        id = "de",
        percentagesByName = mapOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.3, "6" to 0.0),
    )

    val germanLevels: ImmutableList<RubricLevel> = Levels.forGradeScale(germanScale)

    /** Custom levels whose ends land one ulp below a whole percent (0.29 − 0.01, 0.35 − 0.01). */
    val customLevels: ImmutableList<RubricLevel> = Levels.forCustomLevels(
        persistentListOf(
            CustomLevel(id = "top", name = "Top", startPercent = 0.35),
            CustomLevel(id = "mid", name = "Mid", startPercent = 0.29),
            CustomLevel(id = "base", name = "Base", startPercent = 0.0),
        ),
    )

    fun descriptor(criterionId: String, levelKey: String, text: String) = Descriptor(RUBRIC_ID, criterionId, levelKey, text)

    fun customLevelsOf(count: Int): ImmutableList<RubricLevel> = Levels.forCustomLevels(
        (0 until count).map { index ->
            CustomLevel(id = "L$index", name = "Level $index", startPercent = (count - 1 - index) / count.toDouble())
        }.toPersistentList(),
    )

    fun modelWithColumns(count: Int): DescriptorEditorModel =
        DescriptorEditorModelBuilder.build(oralExam, customLevelsOf(count), persistentListOf())

    fun gradeScaleOf(id: String, percentagesByName: Map<String, Double>): GradeScale = GradeScale(
        id = id,
        gradeScaleName = id,
        totalPoints = 100.0,
        grades = percentagesByName.map { (name, percentage) ->
            Grade(namedGrade = name, percentage = percentage, idOfGradeScale = id, nameOfScale = id, uuid = "$id-$name")
        }.toPersistentList(),
    )

    fun leafRow(texts: List<String>, name: String = "Accents") = DescriptorLeafRow(
        criterionId = "accents",
        name = name,
        path = "Grammar › $name",
        isSubCriterion = true,
        shareOfTotal = 0.1,
        texts = texts.toImmutableList(),
    )
}
