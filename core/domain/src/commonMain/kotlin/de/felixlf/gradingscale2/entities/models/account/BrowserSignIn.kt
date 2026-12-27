package de.felixlf.gradingscale2.entities.models.account

/** A sign-in which waits for the teacher to finish it in the browser. The app and the page show the same [code]. */
data class BrowserSignIn(val code: String)
