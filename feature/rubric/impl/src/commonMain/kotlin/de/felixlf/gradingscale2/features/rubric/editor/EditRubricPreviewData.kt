package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricSession
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIStateBuilder
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorLoad
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.entities.features.rubric.editor.UsageInputs
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget
import de.felixlf.gradingscale2.features.rubric.components.CriterionSplit
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList

/** The board's "Oral exam, year 9" as a stored rubric, for the editor's previews and renders only. */
internal object EditRubricPreviewData {
    private const val RUBRIC_ID = "oral-exam"

    /** The board fixture: "In use: 2 evaluations · 34 students graded". */
    val inUse: RubricUsage = RubricUsage(gradedEvaluationCount = 2, gradedStudentCount = 34, totalEvaluationCount = 2)
    private val notInUse: RubricUsage = RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = 0)

    val grammarImpact: CriterionGradeCount = CriterionGradeCount(gradeCount = 102, studentCount = 34, evaluationCount = 2)
    val accentsImpact: CriterionGradeCount = CriterionGradeCount(gradeCount = 34, studentCount = 34, evaluationCount = 2)

    val grammarTarget: CriterionDeleteTarget = CriterionDeleteTarget(criterion = WizardPreviewData.oralExamCriteria[1])
    val accentsTarget: CriterionDeleteTarget = CriterionDeleteTarget(
        criterion = WizardPreviewData.oralExamCriteria[1].subCriteria[0],
        parentCriterionId = "grammar",
    )

    val executionImpact: CriterionGradeCount = CriterionGradeCount(gradeCount = 34, studentCount = 34, evaluationCount = 2)
    private val execution: Criterion = WizardPreviewData.oralExamCriteria[2]
    val addToExecution: CriterionSplit = CriterionSplit.AddSub(criterion = execution)
    val moveToExecution: CriterionSplit = CriterionSplit.MoveSub(criterion = execution, movedName = "Range")
    val moveBlankToBlank: CriterionSplit = CriterionSplit.MoveSub(criterion = execution.copy(name = ""), movedName = " ")

    fun state(
        name: String = WizardPreviewData.NAME,
        isInUse: Boolean = false,
        gradeScaleId: String = LevelsPreviewData.grundschule.id,
        levels: LevelsDraft = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade),
        saveStatus: SaveStatus = SaveStatus.Saved,
        syncWord: SyncWord = SyncWord.Unsaid,
        isScaleRestorable: Boolean = false,
    ): EditRubricUIState {
        val wizardState = WizardPreviewData.state(WizardStep.Descriptors)
        val draft = RubricDraft.Empty
            .withBasics(name = name, subject = "Spanish")
            .withCriteria(wizardState.criteria)
            .copy(levels = levels)
            .let {
                it.copy(
                    rubric = it.rubric.copy(
                        id = RUBRIC_ID,
                        gradeScaleId = gradeScaleId,
                        descriptors = wizardState.descriptors.toPersistentList(),
                    ),
                )
            }
        val usageInputs = if (isInUse) {
            UsageInputs(usage = inUse, deleteImpacts = persistentMapOf("grammar" to grammarImpact, "accents" to accentsImpact))
        } else {
            UsageInputs(usage = notInUse, deleteImpacts = persistentMapOf())
        }
        return EditRubricUIStateBuilder.build(
            load = EditorLoad.Loaded(rubricId = RUBRIC_ID, session = EditRubricSession(draft = draft)),
            scales = WizardPreviewData.scales,
            usageInputs = usageInputs,
            saveStatus = saveStatus,
            isScaleRestorable = isScaleRestorable,
        ).copy(syncWord = syncWord)
    }

    fun customLevelsInUse(): EditRubricUIState = state(isInUse = true, levels = LevelsPreviewData.customDraft(80, 60, 40, 0))

    fun scaleDeleted(isInUse: Boolean, isRestorable: Boolean = false): EditRubricUIState =
        state(isInUse = isInUse, gradeScaleId = "deleted-scale", isScaleRestorable = isRestorable)

    /** "Save as draft" in the wizard with every custom level removed. */
    fun withoutLevels(): EditRubricUIState = state(levels = LevelsDraft.StartEmpty)

    /** The rubric of a new install. */
    fun example(): EditRubricUIState = state().copy(rubricId = ExampleRubricId.PREINSTALLED)

    val missing: EditRubricUIState = EditRubricUIState(isLoading = false, isMissing = true, rubricId = RUBRIC_ID)
}
