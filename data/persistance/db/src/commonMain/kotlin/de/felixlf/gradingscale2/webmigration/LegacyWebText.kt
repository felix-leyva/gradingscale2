package de.felixlf.gradingscale2.webmigration

/** Raw stored strings. Passed in as text so that nothing on this path can rename or rewrite a key. */
internal data class LegacyWebText(
    val gradeScales: String?,
    val weightedGrades: String?,
    val rubrics: String?,
)
