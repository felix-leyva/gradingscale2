package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun interface RubricListScreenEntry {
    @Composable
    operator fun invoke(modifier: Modifier)
}
