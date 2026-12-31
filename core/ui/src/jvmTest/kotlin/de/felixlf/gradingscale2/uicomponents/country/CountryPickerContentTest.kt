package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CountryPickerContentTest {
    private val query = TextFieldState()

    @Test
    fun aShorterQuery_showsTheListFromItsStartAgain() = runComposeUiTest {
        show()

        type("ger")
        type("g")

        onNodeWithText("Gabon").assertIsDisplayed()
    }

    @Test
    fun theFirstLetter_showsTheCountriesStartingWithIt() = runComposeUiTest {
        show()

        type("s")

        onNodeWithText(Countries.inLanguage("en").matching("s").first().name).assertIsDisplayed()
    }

    @Test
    fun theChosenAndTheDeviceCountry_areOfferedOnceAboveTheList() = runComposeUiTest {
        show(selectedCode = "ES", deviceCode = "DE")

        onNodeWithText("Spain").assertIsDisplayed().assertIsSelected()
        onNodeWithText("Germany").assertIsDisplayed().assertIsNotSelected()
        onAllNodesWithText("Spain").assertCountEquals(1)

        type("a")

        onNodeWithText("Spain").assertDoesNotExist()
    }

    @Test
    fun nothingMatching_isSaid() = runComposeUiTest {
        show(selectedCode = "ES")

        type("xyzzy")

        onNodeWithText("No country found").assertIsDisplayed()
    }

    @Test
    fun theNamesFollowTheLanguageOfTheTexts() {
        val device = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            runComposeUiTest {
                show()

                type("Germany")

                onNodeWithText("Deutschland").assertIsDisplayed()
            }
        } finally {
            Locale.setDefault(device)
        }
    }

    private fun ComposeUiTest.show(selectedCode: String? = null, deviceCode: String? = null) = setContent {
        AppTheme(darkTheme = false) {
            CountryPickerContent(query, "Country", selectedCode, deviceCode, onPick = {}, modifier = Modifier.height(400.dp))
        }
    }

    private fun ComposeUiTest.type(text: String) {
        runOnIdle { query.setTextAndPlaceCursorAtEnd(text) }
        waitForIdle()
    }
}
