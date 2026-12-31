package de.felixlf.gradingscale2.features.import

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.import.ImportUIState
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ImportScreenRestoreTest {
    /** The filter is read only, so it has no set-text action to find it by. */
    private val isFilterField = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

    /** After process death the UIModel starts again with no country, while saved view state is restored. */
    @Test
    fun filterTextMatchesTheListAfterRestore() = runComposeUiTest {
        var selected by mutableStateOf<Country?>("USA")
        var process by mutableIntStateOf(0)
        var registry = SaveableStateRegistry(restoredValues = null) { true }
        setContent {
            key(process) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    AppTheme { ImportScreen(uiState = uiState(selected), onSendCommand = {}) }
                }
            }
        }
        onNode(isFilterField).assertTextContains("United States")

        val saved = registry.performSave()
        registry = SaveableStateRegistry(restoredValues = saved) { true }
        selected = null
        process = 1
        waitForIdle()

        onNodeWithText("G scale").assertExists()
        onNodeWithText("U scale").assertExists()
        onNode(isFilterField).assertTextContains("All countries")
    }

    private fun uiState(selectedCountry: Country?) = ImportUIState(
        countryGradingScales = persistentListOf(
            CountryGradingScales("Germany", listOf("G scale")),
            CountryGradingScales("USA", listOf("U scale")),
        ),
        displayedGradeScaleDTO = null,
        selectedCountry = selectedCountry,
        error = null,
        isLoading = false,
    )
}
