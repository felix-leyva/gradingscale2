package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CountrySelectorTest {
    @Test
    fun searchingAndPicking_reportsTheCode_andClosesTheList() = runComposeUiTest {
        var picked by mutableStateOf<String?>(null)
        setContent {
            AppTheme(darkTheme = false) {
                CountrySelector(selectedCode = picked, onSelectCountry = { picked = it }, label = "Country")
            }
        }

        onNode(isCountryField()).performClick()
        onNode(hasSetTextAction()).performTextInput("denm")
        onNodeWithText("Denmark").performClick()

        assertEquals("DK", picked)
        onNode(hasSetTextAction()).assertDoesNotExist()
        onNodeWithText("Denmark").assertExists()
    }

    @Test
    fun anErrorText_isShownAndAnnounced() = runComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CountrySelector(selectedCode = null, onSelectCountry = {}, label = "Country", errorText = "A country is needed")
            }
        }

        onNode(SemanticsMatcher.expectValue(SemanticsProperties.Error, "A country is needed")).assertExists()
        onNodeWithText("Choose a country").assertExists()
    }

    @Test
    fun aCodeOutsideTheList_isStillShown() = runComposeUiTest {
        setContent { AppTheme(darkTheme = false) { CountrySelector(selectedCode = "XK", onSelectCountry = {}, label = "Country") } }

        onNodeWithText("XK").assertExists()
    }

    private fun isCountryField() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
}
