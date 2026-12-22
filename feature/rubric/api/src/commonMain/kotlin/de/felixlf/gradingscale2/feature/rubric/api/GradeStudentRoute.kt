package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Grading destination (phone #22, desktop #23). [studentId] is only the start: previous / next switch the student
 * inside the screen and leave the key as it is.
 */
@Serializable
data class GradeStudentRoute(
    val evaluationId: String,
    val studentId: String,
) : NavKey
