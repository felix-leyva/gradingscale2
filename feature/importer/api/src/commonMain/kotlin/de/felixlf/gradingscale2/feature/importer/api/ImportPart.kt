package de.felixlf.gradingscale2.feature.importer.api

import kotlinx.serialization.Serializable

/** The two things which can be imported. Saved by name. */
@Serializable
enum class ImportPart {
    GradeScales,
    Rubrics,
}
