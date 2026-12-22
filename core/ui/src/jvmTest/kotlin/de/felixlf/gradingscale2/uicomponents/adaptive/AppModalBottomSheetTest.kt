package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FOOTER = "footer"
private const val OPENING_MILLIS = 2_000L

@OptIn(ExperimentalTestApi::class)
class AppModalBottomSheetTest {
    private var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
    private var isShown by mutableStateOf(true)

    private fun ComposeUiTest.footerBottom() = onNodeWithTag(FOOTER).getUnclippedBoundsInRoot().bottom

    @Test
    fun `a restored sheet opens again instead of starting expanded`() = runComposeUiTest {
        setContent {
            if (isShown) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    AppModalBottomSheet(onDismissRequest = {}) {
                        Spacer(modifier = Modifier.fillMaxWidth().height(240.dp))
                        Spacer(modifier = Modifier.fillMaxWidth().height(40.dp).testTag(FOOTER))
                    }
                }
            }
        }
        waitForIdle()
        val opened = footerBottom()

        val saved = registry.performSave()
        isShown = false
        waitForIdle()
        mainClock.autoAdvance = false
        registry = SaveableStateRegistry(saved) { true }
        isShown = true
        mainClock.advanceTimeByFrame()
        assertTrue(footerBottom() > opened, "slides in from below")
        mainClock.advanceTimeBy(OPENING_MILLIS)

        assertEquals(opened, footerBottom())
    }
}
