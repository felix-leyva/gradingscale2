package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Navigation stays router-owned (composeApp): the wizard only reports outcomes, so it never touches the back stack
 * and #20/#21 can reuse the same pattern.
 */
fun interface CreateRubricScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onClose: () -> Unit,
        onRubricSaved: (rubricId: String) -> Unit,
    )
}
