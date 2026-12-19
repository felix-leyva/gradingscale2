package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopWizardWidthsTest {
    @Test
    fun forContainer_designWidths() {
        assertEquals(DesktopWizardWidths(main = 903.dp, aside = null), DesktopWizardWidths.forContainer(1196.dp - 1.dp, showsAside = true))
        assertEquals(DesktopWizardWidths(main = 440.dp, aside = 440.dp), DesktopWizardWidths.forContainer(1196.dp, showsAside = true))
        assertEquals(DesktopWizardWidths(main = 524.dp, aside = 440.dp), DesktopWizardWidths.forContainer(1280.dp, showsAside = true))
        assertEquals(DesktopWizardWidths(main = 632.dp, aside = 492.dp), DesktopWizardWidths.forContainer(1440.dp, showsAside = true))
        assertEquals(DesktopWizardWidths(main = 680.dp, aside = 604.dp), DesktopWizardWidths.forContainer(1600.dp, showsAside = true))
    }

    @Test
    fun forContainer_withoutAsideMainFills() {
        assertEquals(DesktopWizardWidths(main = 1148.dp, aside = null), DesktopWizardWidths.forContainer(1440.dp, showsAside = false))
        assertEquals(DesktopWizardWidths(main = 0.dp, aside = null), DesktopWizardWidths.forContainer(100.dp, showsAside = false))
    }
}
