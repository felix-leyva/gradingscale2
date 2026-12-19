package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
 * - Expect one onDraftChange without user input when custom levels must be materialised (OQ-8 A): it carries the
 *   localised 4-level suggestion, so the pure UIModel never needs strings.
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

    LaunchedEffect(gradeScale.id, draft.needsSuggestion(gradeScale)) {
        // Re-check on the latest draft: a user edit landing between launch and first run must not be overwritten.
        val latest = currentDraft
        if (latest.needsSuggestion(currentGradeScale)) {
            currentOnDraftChange(latest.withSuggestion(currentGradeScale, currentNames::presetLabel))
        }
    }

    LevelsStepContent(
        model = model,
        onCommand = { command ->
            currentOnDraftChange(LevelsDraftReducer.reduce(currentDraft, command, currentGradeScale, currentNames, currentCreateId))
        },
        modifier = modifier,
    )
}
