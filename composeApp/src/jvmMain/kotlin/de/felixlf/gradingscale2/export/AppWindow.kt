package de.felixlf.gradingscale2.export

import java.awt.Frame

/** The window of the app is always on top, so it covers what other programs show unless it steps back. AWT thread only. */
internal class AppWindow {
    fun <T> whileNotOnTop(block: (owner: Frame?) -> T): T {
        val frame = Frame.getFrames().firstOrNull { it.isShowing }
        val frameOnTop = frame?.takeIf { it.isAlwaysOnTop }
        frameOnTop?.isAlwaysOnTop = false
        return try {
            block(frame)
        } finally {
            frameOnTop?.isAlwaysOnTop = true
        }
    }
}
