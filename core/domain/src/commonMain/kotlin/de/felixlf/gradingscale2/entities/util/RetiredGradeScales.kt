package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.models.GradeScale

/**
 * Scales that earlier versions shipped and new installs do not get. They exist only to rebuild a deleted one with its exact
 * limits: never seed them, and never use them to decide what is the teacher's own.
 */
fun interface RetiredGradeScales {
    suspend fun getRetiredGradeScales(): List<GradeScale>
}
