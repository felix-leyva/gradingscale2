package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout

/**
 * Transitional: use [AdaptiveLayout] in new code. Kept so the rubric's users compile unchanged while the shared
 * pieces moved to :core:ui; a follow-up renames them and deletes this alias.
 */
internal typealias CriteriaTreeLayout = AdaptiveLayout

@Composable
internal fun currentCriteriaTreeLayout(): CriteriaTreeLayout = currentAdaptiveLayout()
