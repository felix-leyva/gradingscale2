package de.felixlf.gradingscale2.uicomponents.uitext

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NameOrMissingTest {
    @Test
    fun `Only a blank name is replaced and any other stays as typed`() = runComposeUiTest {
        var shown = emptyList<String>()
        setContent { shown = listOf("Anna", "", " \t", " Range ").map { nameOrMissing(it) } }
        waitForIdle()

        assertEquals(listOf("Anna", "Name missing", "Name missing", " Range "), shown)
    }
}
