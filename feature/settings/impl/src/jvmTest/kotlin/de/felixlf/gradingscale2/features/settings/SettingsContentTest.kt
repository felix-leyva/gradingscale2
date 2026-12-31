package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.PRIVACY_POLICY_URL
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.rememberOpenPrivacyPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SettingsContentTest {
    private var policyTaps = 0
    private var closeTaps = 0
    private val commands = mutableListOf<SettingsCommand>()

    private fun runContent(
        layout: AdaptiveLayout = AdaptiveLayout.Phone,
        width: Int = 390,
        height: Int = 800,
        fontScale: Float = 1f,
        openPolicy: @Composable () -> (() -> Unit) = { { policyTaps++ } },
        accountRow: (@Composable () -> Unit)? = null,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                AppTheme {
                    Box(Modifier.requiredSize(width.dp, height.dp)) {
                        SettingsContent(
                            uiState = settingsPreviewState(),
                            layout = layout,
                            version = "2.1.0",
                            onOpenPrivacyPolicy = openPolicy(),
                            onClose = { closeTaps++ },
                            accountRow = accountRow,
                            onCommand = { commands += it },
                        )
                    }
                }
            }
        }
        block()
    }

    @Test
    fun theTitleIsAHeading_andTheVersionStandsBelow() = runContent {
        onNodeWithText("Settings").assert(isHeading()).assertIsDisplayed()
        onNodeWithText("Version 2.1.0").assertIsDisplayed()
    }

    @Test
    fun onlyADialogHasClose() = AdaptiveLayout.entries.forEach { layout ->
        closeTaps = 0
        runContent(layout) {
            if (layout == AdaptiveLayout.Desktop) {
                onNodeWithText("Close").performClick()
                assertEquals(1, closeTaps)
            } else {
                onNodeWithText("Close").assertDoesNotExist()
            }
        }
    }

    @Test
    fun aSmallPhoneWithHugeTextReachesEverything() = AdaptiveLayout.entries.forEach { layout ->
        policyTaps = 0
        commands.clear()
        runContent(layout, width = 320, height = 480, fontScale = 2f) {
            listOf("Lowest percentage", "Middle", "Highest percentage").forEach { option ->
                onNodeWithText(option).performScrollTo().assertIsDisplayed().performClick()
            }
            listOf("Whole", "1 decimal", "2 decimals").forEach { option ->
                onNodeWithText(option).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
            }
            assertEquals(
                ChosenGradePercentage.entries.map { SettingsCommand.ChooseGradePercentage(it) } +
                    ShownDecimals.entries.map { SettingsCommand.ChooseDecimals(it) },
                commands.toList(),
            )
            onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
            assertEquals(1, policyTaps)
            onNodeWithText("Version 2.1.0").performScrollTo().assertIsDisplayed()
            if (layout == AdaptiveLayout.Desktop) onNodeWithText("Close").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun theAccountRow_standsBetweenRoundingAndThePrivacyPolicy_alsoOnASmallPhoneWithHugeText() =
        AdaptiveLayout.entries.forEach { layout ->
            var taps = 0
            val row: @Composable () -> Unit = {
                WindowLinkRow(Icons.Outlined.Person, ACCOUNT_ROW, "Deletion not finished", onClick = { taps++ })
            }
            runContent(layout, width = 320, height = 480, fontScale = 2f, accountRow = row) {
                onNodeWithText(ACCOUNT_ROW).performScrollTo().assertIsDisplayed().performClick()
                assertEquals(1, taps)

                val bounds = onNodeWithText(ACCOUNT_ROW).getUnclippedBoundsInRoot()
                assertTrue(onNodeWithText("2 decimals").getUnclippedBoundsInRoot().bottom <= bounds.top)
                assertTrue(bounds.bottom <= onNodeWithText("Privacy policy").getUnclippedBoundsInRoot().top)
            }
        }

    @Test
    fun withoutAnAccountRow_thePrivacyPolicyIsTheOnlyWayOn() = runContent {
        onNodeWithText(ACCOUNT_ROW).assertDoesNotExist()
        onAllNodes(hasClickAction() and !isSelectable()).assertCountEquals(1)
    }

    @Test
    fun theRowOpensTheRegisteredPage() {
        val opened = mutableListOf<String>()
        runContent(openPolicy = { openWith { opened += it } }) { onNodeWithText("Privacy policy").performClick() }

        assertEquals(listOf(PRIVACY_POLICY_URL), opened)
    }

    @Test
    fun withoutABrowserTheTapDoesNothing() {
        var tries = 0
        runContent(
            openPolicy = {
                openWith {
                    tries++
                    error("nothing opens a link")
                }
            },
        ) {
            onNodeWithText("Privacy policy").performClick()
            onNodeWithText("Settings").assertIsDisplayed()
        }

        assertEquals(1, tries)
    }

    /** What people see in the store, not Play's counter. */
    @Test
    fun theVersionIsTheOneForPeople() {
        assertTrue(Regex("""\d+\.\d+(\.\d+)?""").matches(BuildConfigs.VERSION_NAME), BuildConfigs.VERSION_NAME)
        assertNotEquals(BuildConfigs.VERSION_CODE, BuildConfigs.VERSION_NAME)
    }

    @Composable
    private fun openWith(open: (String) -> Unit): () -> Unit {
        lateinit var openPolicy: () -> Unit
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) = open(uri)
        }
        CompositionLocalProvider(LocalUriHandler provides uriHandler) { openPolicy = rememberOpenPrivacyPolicy() }
        return openPolicy
    }

    private companion object {
        const val ACCOUNT_ROW = "Account and sync"
    }
}
