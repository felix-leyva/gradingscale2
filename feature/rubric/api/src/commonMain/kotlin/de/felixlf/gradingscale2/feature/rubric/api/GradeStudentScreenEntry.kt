package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The grading destination; #22/#23 replace its body without changing this contract. */
fun interface GradeStudentScreenEntry {
    @Composable
    operator fun invoke(
        evaluationId: String,
        studentId: String,
        modifier: Modifier,
        onBack: () -> Unit,
    )
}
