package de.felixlf.gradingscale2.feature.classes.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** All students and the student sheet (phone route). */
fun interface AllStudentsScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onBack: () -> Unit,
    )
}
