package de.felixlf.gradingscale2.features.import

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.import.ImportCommand
import de.felixlf.gradingscale2.entities.features.import.ImportUIState
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ImportScreenTest {
    /** The filter is read only, so it has no set-text action to find it by. */
    private val isFilterField = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

    @Test
    fun filter_offersAllCountries_whenOneIsChosen() = runComposeUiTest {
        val sent = showScreen(selectedCountry = "Germany")

        chooseFromFilter("All countries")

        assertEquals(listOf<ImportCommand>(ImportCommand.SelectCountry(null)), sent)
    }

    @Test
    fun filter_sendsTheChosenCountry() = runComposeUiTest {
        val sent = showScreen(selectedCountry = "Germany")

        chooseFromFilter("Spain")

        assertEquals(listOf<ImportCommand>(ImportCommand.SelectCountry("Spain")), sent)
    }

    @Test
    fun filter_readsAllCountries_whenNoneIsChosen() = runComposeUiTest {
        showScreen(selectedCountry = null)

        onNode(isFilterField).assertTextContains("All countries")
    }

    private fun ComposeUiTest.showScreen(selectedCountry: Country?): List<ImportCommand> {
        val sent = mutableListOf<ImportCommand>()
        val state = ImportUIState(
            countryGradingScales = persistentListOf(
                CountryGradingScales("Germany", listOf("G scale")),
                CountryGradingScales("Spain", listOf("S scale")),
            ),
            displayedGradeScaleDTO = null,
            selectedCountry = selectedCountry,
            error = null,
            isLoading = false,
        )
        setContent { AppTheme { ImportScreen(uiState = state, onSendCommand = { sent += it }) } }
        return sent
    }

    private fun ComposeUiTest.chooseFromFilter(entry: String) {
        onNodeWithText("Filter by country", useUnmergedTree = true).performClick()
        waitForIdle()
        onNode(hasText(entry) and hasClickAction() and hasAnyAncestor(isPopup())).performClick()
        waitForIdle()
    }
}
