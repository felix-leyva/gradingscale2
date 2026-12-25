package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets

/** What the window tells the screens. Like on the real platforms, a dialog that stands above the keyboard is not told of it. */
@OptIn(InternalComposeUiApi::class)
internal class TestAppInsets(private val bars: TestSystemBars, private val keyboard: () -> Int) : PlatformWindowInsets {
    override val systemBars = PlatformInsets(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
    override val ime = PlatformInsets(getBottom = { keyboard() })

    override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets = if (ime) TestAppInsets(bars) { 0 } else this
}
