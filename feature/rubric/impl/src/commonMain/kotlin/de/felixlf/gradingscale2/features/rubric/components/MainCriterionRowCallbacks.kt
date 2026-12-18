package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal data class MainCriterionRowCallbacks(
    val onToggleExpand: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onWeightClick: () -> Unit,
    val onDeleteClick: () -> Unit,
    val dragCallbacks: CriteriaDragCallbacks,
)
