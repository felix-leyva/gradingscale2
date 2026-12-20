package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The editor route's screen. Navigation stays router-owned: the screen reports outcomes and composeApp changes the
 * back stack. [onOpenRubric] opens another rubric in place of this one (Duplicate → the copy), so Back still returns
 * to the list. [onUseForEvaluation] is null until evaluations exist (#21); the button then renders disabled.
 */
fun interface EditRubricScreenEntry {
    @Composable
    operator fun invoke(
        rubricId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onOpenRubric: (rubricId: String) -> Unit,
        onUseForEvaluation: ((rubricId: String) -> Unit)?,
    )
}
