package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Navigation stays router-owned (composeApp): the wizard only reports outcomes and never touches the back stack.
 */
fun interface CreateRubricScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onClose: () -> Unit,
        onRubricSaved: (rubricId: String) -> Unit,
    )
}
