package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList

/**
 * The selected slice id is the only state of the share pie and purely visual, so it lives in the Stateful
 * containers instead of a UIModel. Saved across rotation; reset when the criteria change.
 */
@Composable
internal fun rememberGradeShareSelectionState(criteria: ImmutableList<Criterion>): MutableState<String?> =
    rememberSaveable(criteria) { mutableStateOf(null) }
