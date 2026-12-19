package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable

/**
 * Display and interaction snapshot for a single sibling criterion row inside the Weights Editor.
 */
@Immutable
internal data class WeightCriterionItem(
    val id: String,
    val name: String,
    val weightPercent: Int,
    val weightFraction: Double,
    val fieldText: String,
    val isLocked: Boolean,
    val canChange: Boolean,
    val isSoleUnlocked: Boolean,
    val showSoleUnlockedNote: Boolean,
    val canToggleLock: Boolean,
    val maxAllowedPercent: Int,
    val lockedOthersPercent: Int,
    val isFocused: Boolean,
    val feedback: WeightFieldFeedback?,
)
