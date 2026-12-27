package de.felixlf.gradingscale2.account.browser

import java.net.URI

/** Opens an address in the teacher's browser. Blocks for a moment: not for the UI thread. */
internal fun interface BrowserOpener {
    /** False if no browser could be started. */
    fun open(address: URI): Boolean
}
