package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The Rubrics tab; it reports "new" and "open" so composeApp can push the wizard or the editor route. */
fun interface RubricListScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onCreateRubric: () -> Unit,
        onOpenRubric: (rubricId: String) -> Unit,
    )
}
