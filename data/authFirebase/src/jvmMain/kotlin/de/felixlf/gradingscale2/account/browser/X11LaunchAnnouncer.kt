package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import com.sun.jna.NativeLong
import com.sun.jna.platform.unix.X11

/**
 * Announces over X11, which AWT uses on Wayland too (Xwayland). The id carries the X server's time: without it the desktop
 * treats the launch as older than what the teacher does now and keeps the focus where it is. Null without libX11 or a display.
 */
internal class X11LaunchAnnouncer : LaunchAnnouncer {
    override fun announce(): String? = try {
        Either.catch { announceOn(X11.INSTANCE) }.getOrNull()
    } catch (_: LinkageError) {
        null
    }

    private fun announceOn(x11: X11): String? {
        val display = x11.XOpenDisplay(null) ?: return null
        return try {
            val root = x11.XDefaultRootWindow(display)
            val window = x11.XCreateSimpleWindow(display, root, -1, -1, 1, 1, 0, 0, 0)
            val time = serverTime(x11, display, window) ?: return null
            val id = "gradingscale-${ProcessHandle.current().pid()}-${time}_TIME$time"
            send(x11, display, root, window, StartupMessage(id, x11.XDefaultScreen(display)))
            x11.XDestroyWindow(display, window)
            id
        } finally {
            x11.XCloseDisplay(display)
        }
    }

    /** X11 has no request for its time; changing a property of an own window makes the server report it. */
    private fun serverTime(x11: X11, display: X11.Display, window: X11.Window): Long? {
        x11.XSelectInput(display, window, NativeLong(X11.PropertyChangeMask.toLong()))
        val property = x11.XInternAtom(display, "_GRADINGSCALE_TIME", false)
        x11.XChangeProperty(display, window, property, X11.XA_STRING, BYTE_FORMAT, APPEND, null, 0)
        // After the sync the event is here or never comes; waiting for it could hang the sign-in beyond its time limit.
        x11.XSync(display, false)
        val event = X11.XEvent()
        if (!x11.XCheckWindowEvent(display, window, NativeLong(X11.PropertyChangeMask.toLong()), event)) return null
        event.setType(X11.XPropertyEvent::class.java)
        event.read()
        return event.xproperty.time.toLong()
    }

    private fun send(x11: X11, display: X11.Display, root: X11.Window, window: X11.Window, message: StartupMessage) {
        val first = x11.XInternAtom(display, "_NET_STARTUP_INFO_BEGIN", false)
        val rest = x11.XInternAtom(display, "_NET_STARTUP_INFO", false)
        message.chunks.forEachIndexed { index, chunk ->
            val event = X11.XEvent()
            event.setType(X11.XClientMessageEvent::class.java)
            event.xclient.type = X11.ClientMessage
            event.xclient.window = window
            event.xclient.message_type = if (index == 0) first else rest
            event.xclient.format = BYTE_FORMAT
            event.xclient.data.setType(ByteArray::class.java)
            event.xclient.data.b = chunk
            x11.XSendEvent(display, root, 0, NativeLong(X11.PropertyChangeMask.toLong()), event)
        }
        x11.XSync(display, false)
    }

    private companion object {
        const val BYTE_FORMAT = 8
        const val APPEND = 2
    }
}
