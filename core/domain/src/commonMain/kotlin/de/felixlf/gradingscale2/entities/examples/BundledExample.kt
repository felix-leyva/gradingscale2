package de.felixlf.gradingscale2.entities.examples

import kotlinx.serialization.Serializable

/** [gradeScaleId] is a scale of new installs; the seeder falls back to the first of them. */
@Serializable
data class BundledExample(val gradeScaleId: String, val rubric: ExampleRubric)
