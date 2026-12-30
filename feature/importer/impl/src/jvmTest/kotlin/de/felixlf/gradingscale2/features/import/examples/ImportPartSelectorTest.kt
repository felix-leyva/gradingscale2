package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A word of a part is never broken in the middle (#350). */
@OptIn(ExperimentalTestApi::class)
class ImportPartSelectorTest {
    private fun tops(fontScale: Float, check: (scalesTop: Float, rubricsTop: Float) -> Unit) {
        val selected = mutableListOf<Int>()
        runDesktopComposeUiTest(width = 320, height = 640) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                    AppTheme {
                        ImportPartSelector(persistentListOf("Notenschlüssel", "Raster"), 1, onSelect = selected::add, groupLabel = "")
                    }
                }
            }

            onNodeWithText("Raster").assertIsSelected()
            onNodeWithText("Notenschlüssel").performClick()

            assertEquals(listOf(0), selected)
            check(
                onNodeWithText("Notenschlüssel").getBoundsInRoot().top.value,
                onNodeWithText("Raster").getBoundsInRoot().top.value,
            )
        }
    }

    @Test
    fun `The parts stand side by side where their words fit`() = tops(fontScale = 1f) { scales, rubrics ->
        assertEquals(scales, rubrics)
    }

    @Test
    fun `The parts stand below each other where a word would break`() = tops(fontScale = 2f) { scales, rubrics ->
        assertTrue(rubrics > scales)
    }
}
