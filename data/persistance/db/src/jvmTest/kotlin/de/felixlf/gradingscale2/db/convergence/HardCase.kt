package de.felixlf.gradingscale2.db.convergence

/**
 * One conflict that is worth a script of its own. [prepare] is on all devices before [edits], which two devices make without
 * seeing each other. [wrongAt] says what is wrong with the outcome on one device, or null.
 */
internal class HardCase(
    val name: String,
    val prepare: suspend TeacherAtDevice.() -> Unit = {},
    /** By the second device after [prepare]. The third one does not get it, so that it goes into the conflict with an older version. */
    val unknownToThird: suspend TeacherAtDevice.() -> Unit = {},
    /** Whether the other editing device has a whole round between the pull and the push of the one that syncs first. */
    val isRace: Boolean = false,
    val edits: suspend (first: TeacherAtDevice, second: TeacherAtDevice) -> Unit,
    val wrongAt: suspend (HardCaseEnd) -> String?,
)
