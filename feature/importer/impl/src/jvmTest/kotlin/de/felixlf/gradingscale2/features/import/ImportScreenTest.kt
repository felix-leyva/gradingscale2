package de.felixlf.gradingscale2.features.import

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.entities.features.import.ImportCommand
import de.felixlf.gradingscale2.entities.features.import.ImportUIState
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.PRIVACY_POLICY_URL
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.StringResource
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ImportScreenTest {
    private val deviceLocale = Locale.getDefault()

    @AfterTest
    fun resetLanguage() = Locale.setDefault(deviceLocale)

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
    fun countriesAreShownInTheLanguage_andSentAsFiled() = runComposeUiTest {
        Locale.setDefault(Locale.GERMAN)
        val sent = showScreen(selectedCountry = "Germany")
        waitUntil { onAllNodesWithText("Deutschland").fetchSemanticsNodes().isNotEmpty() }

        onNode(isFilterField).assertTextContains("Deutschland")
        onNode(isFilterField).performClick()
        waitForIdle()
        onNode(hasText("Spanien") and hasClickAction() and hasAnyAncestor(isPopup())).performClick()
        waitForIdle()

        assertEquals(listOf<ImportCommand>(ImportCommand.SelectCountry("Spain")), sent)
    }

    @Test
    fun filter_readsAllCountries_whenNoneIsChosen() = runComposeUiTest {
        showScreen(selectedCountry = null)

        onNode(isFilterField).assertTextContains("All countries")
    }

    @Test
    fun privacyPolicy_opensThePolicyPage() = runComposeUiTest {
        val opened = mutableListOf<String>()
        showScreen(selectedCountry = null, openUri = { opened += it })

        onNodeWithText("Privacy policy").performClick()

        assertEquals(listOf(PRIVACY_POLICY_URL), opened)
    }

    @Test
    fun privacyPolicy_staysWhenTheListCannotBeLoaded() = runComposeUiTest {
        showScreen(selectedCountry = null, error = Res.string.import_grade_get_remote_grades_error)

        onNodeWithText("Privacy policy").assertIsDisplayed()
    }

    @Test
    fun privacyPolicy_doesNothingWhenNothingCanOpenIt() = runComposeUiTest {
        showScreen(selectedCountry = null, openUri = { throw IllegalArgumentException("no browser") })

        onNodeWithText("Privacy policy").performClick()

        onNodeWithText("Privacy policy").assertIsDisplayed()
    }

    private fun ComposeUiTest.showScreen(
        selectedCountry: Country?,
        error: StringResource? = null,
        openUri: (String) -> Unit = {},
    ): List<ImportCommand> {
        val sent = mutableListOf<ImportCommand>()
        val state = ImportUIState(
            countryGradingScales = persistentListOf(
                CountryGradingScales("Germany", listOf("G scale")),
                CountryGradingScales("Spain", listOf("S scale")),
            ),
            displayedGradeScaleDTO = null,
            selectedCountry = selectedCountry,
            error = error,
            isLoading = false,
        )
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) = openUri(uri)
        }
        setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                AppTheme { ImportScreen(uiState = state, onSendCommand = { sent += it }) }
            }
        }
        return sent
    }

    private fun ComposeUiTest.chooseFromFilter(entry: String) {
        onNodeWithText("Filter by country", useUnmergedTree = true).performClick()
        waitForIdle()
        onNode(hasText(entry) and hasClickAction() and hasAnyAncestor(isPopup())).performClick()
        waitForIdle()
    }
}
