package de.felixlf.gradingscale2.device

import kotlin.test.Test
import kotlin.test.assertEquals

class AppVisibilityStateTest {
    private val sut = AppVisibilityState(runsWhileHidden = false)

    @Test
    fun the_app_is_hidden_until_a_window_is_shown() {
        assertEquals(false, sut.isVisible.value)
        sut.onWindowShown()
        assertEquals(true, sut.isVisible.value)
        sut.onWindowHidden()
        assertEquals(false, sut.isVisible.value)
        sut.onWindowShown()
        assertEquals(true, sut.isVisible.value)
    }

    /** A second Activity is shown before the first one is hidden. */
    @Test
    fun the_app_is_visible_while_one_of_its_windows_is() {
        sut.onWindowShown()
        sut.onWindowShown()
        sut.onWindowHidden()
        assertEquals(true, sut.isVisible.value)
        sut.onWindowHidden()
        assertEquals(false, sut.isVisible.value)
    }
}
