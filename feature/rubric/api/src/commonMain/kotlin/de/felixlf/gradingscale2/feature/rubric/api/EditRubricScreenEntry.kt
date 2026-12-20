package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The editor route's screen. Navigation stays router-owned: the screen reports outcomes and composeApp changes the
 * back stack. [onOpenRubric] opens another rubric in place of this one (Duplicate → the copy), so Back still returns
 * to the list. [onUseForEvaluation] opens the rubric's evaluations; composeApp passes it since #21 (null still renders
 * the button disabled).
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
