package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PasteNamesFieldTest {
    private val sentTexts = mutableListOf<String>()
    private var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
    private var isOpen by mutableStateOf(true)

    private fun ComposeUiTest.showField(initialText: String) = setContent {
        AppTheme {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                if (isOpen) PasteNamesField(initialText, onTextChange = { sentTexts += it }, isDesktop = false, readOnly = false)
            }
        }
    }

    @Test
    fun `the text of the draft is not sent back`() = runComposeUiTest {
        showField(initialText = "Mia Koch")
        waitForIdle()
        assertEquals(emptyList(), sentTexts)

        onNode(hasSetTextAction()).performTextInput("\n")
        waitForIdle()
        assertEquals(1, sentTexts.size)
    }

    @Test
    fun `names restored after the app was stopped are sent to the empty draft`() = runComposeUiTest {
        showField(initialText = "")
        onNode(hasSetTextAction()).performTextInput("Mia Koch\nEmre Yilmaz")
        waitForIdle()

        val saved = registry.performSave()
        isOpen = false
        waitForIdle()
        sentTexts.clear()
        registry = SaveableStateRegistry(saved) { true }
        isOpen = true
        waitForIdle()

        assertEquals(listOf("Mia Koch\nEmre Yilmaz"), sentTexts)
    }
}
