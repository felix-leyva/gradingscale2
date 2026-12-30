package de.felixlf.gradingscale2.feature.weightedcalculator.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun interface WeightedCalculatorScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        /** Opens the settings of the app; null where the navigation rail has the button already. */
        onOpenSettings: (() -> Unit)?,
    )
}
