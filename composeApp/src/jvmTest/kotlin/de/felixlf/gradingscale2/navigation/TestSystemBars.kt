package de.felixlf.gradingscale2.navigation

/** What the phone itself covers of the window, in dp: status bar, and the bar with three buttons or for gestures. */
internal data class TestSystemBars(val left: Int = 0, val top: Int = 0, val right: Int = 0, val bottom: Int = 0) {
    companion object {
        val None = TestSystemBars()
        val UprightThreeButtons = TestSystemBars(top = 24, bottom = 48)
        val SidewaysThreeButtons = TestSystemBars(top = 24, right = 48)
        val SidewaysThreeButtonsLeft = TestSystemBars(left = 48, top = 24)
        val SidewaysGestures = TestSystemBars(top = 24, bottom = 24)
    }
}
