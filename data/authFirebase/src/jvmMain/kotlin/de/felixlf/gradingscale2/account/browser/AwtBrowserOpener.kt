package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import java.awt.Desktop
import java.net.URI

internal class AwtBrowserOpener : BrowserOpener {
    override fun open(address: URI): Boolean = Either.catch {
        val isSupported = Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
        if (isSupported) Desktop.getDesktop().browse(address)
        isSupported
    }.getOrNull() == true
}
