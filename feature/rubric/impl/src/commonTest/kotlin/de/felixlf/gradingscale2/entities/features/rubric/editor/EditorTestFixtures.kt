package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The board's oral exam as a stored rubric on Grundschule (WizardTestFixtures tree), plus usage and grade helpers. */
internal object EditorTestFixtures {
    const val RUBRIC_ID = "r1"
    val grundschule: GradeScale = WizardTestFixtures.grundschule
    val kmk: GradeScale = WizardTestFixtures.kmk
    val nds: GradeScale = WizardTestFixtures.nds
    val scales: ImmutableList<GradeScale> = WizardTestFixtures.scales
    val oralExam: PersistentList<Criterion> = WizardTestFixtures.oralExam

    val inUse = RubricUsage(gradedEvaluationCount = 2, gradedStudentCount = 34, totalEvaluationCount = 2)
    val notInUse = RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = 1)
    val notUsed = RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = 0)

    val customLevels: PersistentList<CustomLevel> = listOf(0.8, 0.6, 0.4, 0.0).mapIndexed { index, start ->
        CustomLevel(id = "level-$index", name = "Level $index", startPercent = start)
    }.toPersistentList()

    fun storedRubric(
        name: String = "Oral exam",
        gradeScaleId: String = grundschule.id,
        levelMode: LevelMode = LevelMode.OnePerGrade,
        criteria: PersistentList<Criterion> = oralExam,
        isDraft: Boolean = false,
    ): Rubric = Rubric(
        id = RUBRIC_ID,
        name = name,
        subject = "Spanish",
        gradeScaleId = gradeScaleId,
        levelMode = levelMode,
        criteria = criteria,
        descriptors = WizardTestFixtures.leafIds
            .filter { leaf -> criteria.any { it.id == leaf || it.subCriteria.any { sub -> sub.id == leaf } } }
            .flatMap { leaf ->
                (1..6).map { grade ->
                    Descriptor(rubricId = RUBRIC_ID, criterionId = leaf, levelKey = "${grundschule.id}-$grade", text = "$leaf $grade")
                }
            }.toPersistentList(),
        isDraft = isDraft,
    )

    /** The same rubric with its texts on KMK, one per grade and leaf. */
    fun storedRubricOnKmk(): Rubric = storedRubric(gradeScaleId = kmk.id).let { rubric ->
        val descriptors = WizardTestFixtures.leafIds.flatMap { leaf ->
            kmk.grades.map { Descriptor(rubricId = RUBRIC_ID, criterionId = leaf, levelKey = it.uuid, text = "$leaf ${it.namedGrade}") }
        }
        rubric.copy(descriptors = descriptors.toPersistentList())
    }

    /** What versions before #97 created after all scales were deleted: the same scale and id, but new grade ids. */
    fun GradeScale.withNewGradeIds(): GradeScale = copy(grades = grades.map { it.copy(uuid = "new-${it.uuid}") }.toPersistentList())

    fun session(rubric: Rubric = storedRubric()): EditRubricSession = EditRubricSession(draft = RubricDraft.fromRubric(rubric))

    fun context(usage: RubricUsage? = notInUse, scales: ImmutableList<GradeScale> = this.scales): EditContext =
        EditContext(scales = scales, usage = usage)

    fun grade(criterionId: String, student: String = "s1", evaluation: String = "e1", level: String = "${grundschule.id}-2") =
        CriterionGrade(evaluationId = evaluation, studentId = student, criterionId = criterionId, levelKey = level)

    fun count(grades: Int, students: Int = grades, evaluations: Int = 1) =
        CriterionGradeCount(gradeCount = grades, studentCount = students, evaluationCount = evaluations)

    /** oralExam without Grammar (index 1); weights are re-balanced so the rubric stays valid. */
    val withoutGrammar: PersistentList<Criterion> = persistentListOf(
        oralExam[0].copy(weight = 0.5),
        oralExam[2].copy(weight = 0.5),
    )
}
