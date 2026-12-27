package de.felixlf.gradingscale2.export

import java.awt.Frame
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

/** The window of the app is always on top, so it covers what other programs show unless it steps back. AWT thread only. */
internal class AppWindow {
    private val shown: Frame? get() = Frame.getFrames().firstOrNull { it.isShowing }

    fun <T> whileNotOnTop(block: (owner: Frame?) -> T): T {
        val frame = shown
        val frameOnTop = frame?.takeIf { it.isAlwaysOnTop }
        frameOnTop?.isAlwaysOnTop = false
        return try {
            block(frame)
        } finally {
            frameOnTop?.isAlwaysOnTop = true
        }
    }

    /** Until the teacher comes back to it. */
    fun stepBack() {
        val frame = shown?.takeIf { it.isAlwaysOnTop } ?: return
        frame.isAlwaysOnTop = false
        frame.addWindowFocusListener(
            object : WindowAdapter() {
                override fun windowGainedFocus(event: WindowEvent) {
                    frame.isAlwaysOnTop = true
                    frame.removeWindowFocusListener(this)
                }
            },
        )
    }
}
