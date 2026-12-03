package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/**
 * A custom performance level defined for a rubric when [LevelMode.Custom] is used.
 */
@Serializable
data class CustomLevel(
    val id: String,
    val name: String,
    val startPercent: Int,
)
