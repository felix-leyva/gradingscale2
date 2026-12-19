package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The editor route's screen; [onBack] lets the router pop it without the screen knowing the back stack. */
fun interface EditRubricScreenEntry {
    @Composable
    operator fun invoke(
        rubricId: String,
        modifier: Modifier,
        onBack: () -> Unit,
    )
}
