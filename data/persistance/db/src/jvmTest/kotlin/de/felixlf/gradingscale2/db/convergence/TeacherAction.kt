package de.felixlf.gradingscale2.db.convergence

/**
 * One thing a teacher does on a device. [perform] says to what, or null if nothing here can be used for it. [weight]: how often
 * it is chosen, compared with the others.
 */
internal class TeacherAction(val name: String, val weight: Int, val perform: suspend TeacherAtDevice.() -> String?)
