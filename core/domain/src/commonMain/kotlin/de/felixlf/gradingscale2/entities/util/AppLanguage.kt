package de.felixlf.gradingscale2.entities.util

/** The text language of the app, not of the device: it is whatever strings.xml the app shows. */
fun interface AppLanguage {
    /** Two letters, for example "en". */
    suspend operator fun invoke(): String
}
