package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The list of rubrics, the first screen of the part Rubrics; it reports "new" and "open" so composeApp can open the
 * wizard or the editor route. [onFindShared] leads to the rubrics of other teachers; null where there is no sharing.
 */
fun interface RubricListScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onCreateRubric: () -> Unit,
        onOpenRubric: (rubricId: String) -> Unit,
        onFindShared: (() -> Unit)?,
    )
}
