package de.felixlf.gradingscale2.features.rubric.a11y

import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorReducer
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIState
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.persistentListOf

/** Weights editor states of the checklist: normal, too high (95 > max 75), only one unlocked, and in use. */
internal object RubricA11yWeightsStates {
    private const val IN_USE_WARNING = "In use: applying recalculates the final grades of 34 students in 2 evaluations."

    private val criteria = persistentListOf(
        Criterion(id = "vocab", name = "Vocabulary", weight = 0.30),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.40,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.25),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
                Criterion(id = "structure", name = "Sentence structure and word order", weight = 0.25),
            ),
        ),
        Criterion(id = "exec", name = "Execution", weight = 0.30),
    )

    private val subRequest = WeightEditRequest.SubCriteria(parentCriterionId = "grammar", parentIndex = 1, focusedIndex = 1)

    val normal: WeightsEditorUIState = WeightsEditorReducer.toUIState(
        WeightsEditorReducer.toggleLock(
            WeightsEditorReducer.createInitialDraft(
                criteria = criteria,
                request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 1),
                inUseWarning = null,
            ),
            index = 2,
        ),
    )

    val tooHigh: WeightsEditorUIState = run {
        val locked = WeightsEditorReducer.toggleLock(subDraft(inUseWarning = null), index = 0)
        WeightsEditorReducer.toUIState(WeightsEditorReducer.evaluateFieldInput(locked, index = 1, rawText = "95"))
    }

    val soleUnlocked: WeightsEditorUIState = run {
        val oneLocked = WeightsEditorReducer.toggleLock(subDraft(inUseWarning = null), index = 0)
        WeightsEditorReducer.toUIState(WeightsEditorReducer.toggleLock(oneLocked, index = 2))
    }

    val inUse: WeightsEditorUIState = WeightsEditorReducer.toUIState(subDraft(inUseWarning = IN_USE_WARNING))

    private fun subDraft(inUseWarning: String?) =
        WeightsEditorReducer.createInitialDraft(criteria = criteria, request = subRequest, inUseWarning = inUseWarning)
}
