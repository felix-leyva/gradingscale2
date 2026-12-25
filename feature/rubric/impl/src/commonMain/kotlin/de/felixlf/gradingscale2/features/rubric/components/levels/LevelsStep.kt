package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import kotlin.uuid.Uuid

/**
 * Wizard step 3 (#18 hosts it). Owns no domain state, only UI mechanics (text-field sync, lazy list state); new level
 * ids come from [createId].
 *
 * Host contract:
 * - Store [draft] **synchronously** in the onDraftChange handler, as in #17: a late echo would overwrite a "starts
 *   at" value mid-typing.
 * - Materialise a missing suggestion in the host (OQ-8 A), for every step and once: CreateRubricScreen does it. Until the
 *   draft comes back with it, the rows already show the same levels.
 * - Read Next enablement from draft.canProceed(gradeScale); on save, write draft.toLevelMode(gradeScale).
 * - Give the step a bounded-height slot and never put it inside another verticalScroll: it is a LazyColumn.
 */
@Composable
internal fun LevelsStep(
    gradeScale: GradeScale,
    draft: LevelsDraft,
    onDraftChange: (LevelsDraft) -> Unit,
    modifier: Modifier = Modifier,
    createId: () -> String = { Uuid.random().toString() },
) {
    val names = rememberLevelDefaultNames()
    val model = rememberLevelsStepModel(gradeScale, draft, names)
    val currentDraft by rememberUpdatedState(draft)
    val currentNames by rememberUpdatedState(names)
    val currentGradeScale by rememberUpdatedState(gradeScale)
    val currentOnDraftChange by rememberUpdatedState(onDraftChange)
    val currentCreateId by rememberUpdatedState(createId)

    LevelsStepContent(
        model = model,
        onCommand = { command ->
            currentOnDraftChange(LevelsDraftReducer.reduce(currentDraft, command, currentGradeScale, currentNames, currentCreateId))
        },
        modifier = modifier,
    )
}
