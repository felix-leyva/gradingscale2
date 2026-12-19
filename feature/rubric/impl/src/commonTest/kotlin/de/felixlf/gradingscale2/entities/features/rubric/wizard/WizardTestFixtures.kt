package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

internal object WizardTestFixtures {
    val grundschule: GradeScale = LevelsTestFixtures.grundschule
    val kmk: GradeScale = LevelsTestFixtures.kmk

    /** Niedersachsen Französisch und Spanisch (grade_in_scale.json): six grades like Grundschule, other thresholds. */
    val nds: GradeScale = GradeScale(
        id = "nds",
        gradeScaleName = "Scale nds",
        totalPoints = 100.0,
        grades = listOf(0.875, 0.75, 0.625, 0.5, 0.25, 0.0).mapIndexed { index, percentage ->
            Grade(
                namedGrade = "${index + 1}",
                percentage = percentage,
                idOfGradeScale = "nds",
                nameOfScale = "nds",
                uuid = "nds-${index + 1}",
            )
        }.toPersistentList(),
    )

    val scales = persistentListOf(grundschule, kmk, nds)

    /** Design tree: Vocabulary (Range, Word choice), Grammar (Accents, Conjugation, Sentence structure), Execution. */
    val oralExam: PersistentList<Criterion> = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.3,
            subCriteria = persistentListOf(
                Criterion(id = "range", name = "Range", weight = 0.6),
                Criterion(id = "choice", name = "Word choice", weight = 0.4),
            ),
        ),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.4,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.25),
                Criterion(id = "conj", name = "Conjugation", weight = 0.5),
                Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
            ),
        ),
        Criterion(id = "exec", name = "Execution", weight = 0.3),
    )

    val leafIds = listOf("range", "choice", "accents", "conj", "structure", "exec")

    fun gradeKey(grade: Int): String = "grundschule-$grade"

    /** One-per-grade Grundschule session with every cell written except [missing] (leafId to grade). */
    fun writtenSession(
        step: WizardStep = WizardStep.Review,
        missing: Set<Pair<String, Int>> = emptySet(),
    ): CreateRubricSession {
        val descriptors = leafIds.flatMap { leaf ->
            (1..6).filterNot { (leaf to it) in missing }.map { grade ->
                Descriptor(rubricId = "", criterionId = leaf, levelKey = gradeKey(grade), text = "$leaf $grade")
            }
        }.toPersistentList()
        val draft = RubricDraft.Empty
            .withBasics(name = "Oral exam", subject = "Spanish")
            .withCriteria(oralExam)
            .let { it.copy(rubric = it.rubric.copy(gradeScaleId = grundschule.id, descriptors = descriptors)) }
        return CreateRubricSession.Initial.copy(draft = draft, step = step)
    }

    /** Custom mode with a missing list → invalid levels on any scale. */
    val invalidLevels = LevelsDraft(modeChoice = LevelModeChoice.Custom, customLevels = persistentListOf())
}
