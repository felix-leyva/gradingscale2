package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

/** The handle of a sheet has its own space above the title. */
internal fun exportContentPadding(layout: AdaptiveLayout): PaddingValues = when (layout) {
    AdaptiveLayout.Phone -> PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp)
    AdaptiveLayout.Desktop -> PaddingValues(24.dp)
}
