package de.felixlf.gradingscale2.db.convergence

/**
 * One conflict that is worth a script of its own. [prepare] is on all devices before [edits], which two devices make without
 * seeing each other. [wrongAt] says what is wrong with the outcome on one device, or null.
 */
internal class HardCase(
    val name: String,
    val prepare: suspend TeacherAtDevice.() -> Unit = {},
    val edits: suspend (first: TeacherAtDevice, second: TeacherAtDevice) -> Unit,
    val wrongAt: suspend (HardCaseEnd) -> String?,
)
