package de.felixlf.gradingscale2.entities.usecases

/**
 * Gives this install its built-in scales. One instance: its lock keeps the list and the removal of all data from creating
 * them twice.
 */
internal interface BuiltInGradeScaleSeeder {
    /** Does nothing once they were created, whatever the teacher did with them since. False = they may be missing, call again later. */
    suspend fun createOnce(): Boolean
}
