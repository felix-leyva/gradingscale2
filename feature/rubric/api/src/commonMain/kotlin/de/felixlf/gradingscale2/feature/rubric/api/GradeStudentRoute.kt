package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Grading destination keyed by evaluation + student. #21 renders a minimal placeholder (OQ-7 A);
 * #22 (phone) and #23 (desktop) replace the body behind the same key and entry, so no navigation changes then.
 */
@Serializable
data class GradeStudentRoute(
    val evaluationId: String,
    val studentId: String,
) : NavKey
