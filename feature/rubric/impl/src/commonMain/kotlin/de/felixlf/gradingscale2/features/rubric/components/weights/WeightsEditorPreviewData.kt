package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList

/** Sample states for weights editor previews only. */
internal object WeightsEditorPreviewData {
    val oralExamSiblings: ImmutableList<Criterion> = persistentListOf(
        Criterion(id = "vocab", name = "Vocabulary", weight = 0.25),
        Criterion(id = "grammar", name = "Grammar", weight = 0.50),
        Criterion(id = "execution", name = "Execution", weight = 0.25),
    )

    val subCriteriaSiblings: ImmutableList<Criterion> = persistentListOf(
        Criterion(id = "accents", name = "Accents", weight = 0.25),
        Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
        Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
    )

    val singleSibling: ImmutableList<Criterion> = persistentListOf(
        Criterion(id = "presentation", name = "Presentation", weight = 1.0),
    )

    val defaultMain: WeightsEditorUIState = buildState(
        scope = WeightsEditorScope.MainCriteria,
        siblings = oralExamSiblings,
        locks = persistentListOf(false, false, false),
        focusedIndex = 1,
    )

    val lockedWithError: WeightsEditorUIState = buildState(
        scope = WeightsEditorScope.MainCriteria,
        siblings = oralExamSiblings,
        locks = persistentListOf(true, false, false),
        focusedIndex = 1,
        drafts = persistentMapOf(
            1 to WeightsEditorFieldDraft(
                text = "80",
                error = WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25),
                revertNotice = null,
            ),
        ),
    )

    val revertedWithInUseWarning: WeightsEditorUIState = buildState(
        scope = WeightsEditorScope.SubCriteria(parentName = "Grammar"),
        siblings = subCriteriaSiblings,
        locks = persistentListOf(true, false, false),
        focusedIndex = 1,
        inUseWarning = "14 students have already been graded with this rubric. Changing weights recalculates their scores.",
        drafts = persistentMapOf(
            1 to WeightsEditorFieldDraft(
                text = "50",
                error = null,
                revertNotice = WeightsEditorRevertNotice(
                    previousPercent = 50,
                    reason = WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25),
                ),
            ),
        ),
    )

    val singleUnlocked: WeightsEditorUIState = buildState(
        scope = WeightsEditorScope.MainCriteria,
        siblings = oralExamSiblings,
        locks = persistentListOf(true, false, true),
        focusedIndex = 1,
    )

    val singleItem: WeightsEditorUIState = buildState(
        scope = WeightsEditorScope.MainCriteria,
        siblings = singleSibling,
        locks = persistentListOf(false),
        focusedIndex = 0,
    )

    private fun buildState(
        scope: WeightsEditorScope,
        siblings: ImmutableList<Criterion>,
        locks: ImmutableList<Boolean>,
        focusedIndex: Int,
        inUseWarning: String? = null,
        drafts: ImmutableMap<Int, WeightsEditorFieldDraft> = persistentMapOf(),
    ): WeightsEditorUIState = WeightsEditorStateMapper.toUiState(
        scope = scope,
        siblings = siblings,
        inUseWarning = inUseWarning,
        input = WeightsEditorInputState(
            weights = siblings.map { criterion -> criterion.weight }.toImmutableList(),
            locks = locks,
            focusedIndex = focusedIndex,
            drafts = drafts,
        ),
    )
}
