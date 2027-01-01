package de.felixlf.gradingscale2.entities.sync

/** The terms for students' data, which a teacher accepts once per account before the first synchronisation (#476). */
object StudentDataTerms {
    /**
     * Goes up when the text changes in a way that teachers have to accept again. Only a device that is then set up for an
     * account asks: devices that already synchronise are not asked without more work.
     */
    const val VERSION = 1

    /** A higher one was accepted in a newer build, on this or another device. */
    fun isAccepted(version: Int?): Boolean = version != null && version >= VERSION
}
