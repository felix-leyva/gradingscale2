package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.settings_account
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.accountRowState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import kotlin.test.Test

/**
 * PNGs of the settings for the pull request (#397, #398), also with the row of the account (#446); renders only when
 * PREVIEW_OUTPUT_DIR is set.
 */
class SettingsPreviewRenderTest {
    private data class Render(
        val layout: AdaptiveLayout,
        val widthDp: Int,
        val language: String = "en",
        val dark: Boolean = false,
        val fontScale: Float = 1f,
        val decimals: ShownDecimals = ShownDecimals.Two,
        val account: AccountIndicator? = null,
    ) {
        private val theme = if (dark) "dark" else "light"
        val name = listOfNotNull(
            "settings",
            layout.name.lowercase(),
            "$widthDp",
            language,
            "${(fontScale * 100).toInt()}",
            decimals.name.lowercase(),
            account?.name?.lowercase(),
            theme,
        ).joinToString(separator = "-", postfix = ".png")
    }

    private val renders = listOf(false, true).flatMap { dark ->
        ShownDecimals.entries.flatMap { decimals ->
            listOf(
                Render(AdaptiveLayout.Phone, 390, dark = dark, decimals = decimals),
                Render(AdaptiveLayout.Desktop, 440, dark = dark, decimals = decimals),
            )
        }
    } + Render(AdaptiveLayout.Phone, 320, language = "de", fontScale = 2f) + Render(AdaptiveLayout.Phone, 390, language = "es") +
        Render(AdaptiveLayout.Phone, 390, language = "de") + Render(AdaptiveLayout.Phone, 320, language = "de")

    /** Spanish and German devices write a comma. */
    @Composable
    private fun RenderedTheme(render: Render, content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalDecimalSeparator provides if (render.language == "en") '.' else ',') {
            AppTheme(darkTheme = render.dark, content = content)
        }

    private val rendersWithAccount = listOf(false, true).flatMap { dark ->
        listOf(
            Render(AdaptiveLayout.Phone, 390, dark = dark, account = AccountIndicator.Synced),
            Render(AdaptiveLayout.Desktop, 440, dark = dark, account = AccountIndicator.Expired),
        )
    } + listOf(
        Render(AdaptiveLayout.Phone, 320, language = "de", fontScale = 2f, account = AccountIndicator.DeletionOpen),
        Render(AdaptiveLayout.Phone, 390, language = "de", account = AccountIndicator.DeletionOpen),
        Render(AdaptiveLayout.Phone, 390, language = "es", account = AccountIndicator.SignedOut),
        Render(AdaptiveLayout.Phone, 390),
    )

    @Test
    fun renderPreviews() = render("issue-398", renders)

    @Test
    fun renderPreviewsWithTheAccount() = render("issue-446", rendersWithAccount)

    @Composable
    private fun AccountRow(account: AccountIndicator) =
        WindowLinkRow(Icons.Outlined.Person, stringResource(Res.string.settings_account), accountRowState(account), onClick = {})

    private fun render(subdir: String, renders: List<Render>) {
        val before = Locale.getDefault()
        try {
            ComposePreviewRenderer.renderIfEnabled(subdir = subdir) {
                renders.forEach { render ->
                    Locale.setDefault(Locale.forLanguageTag(render.language))
                    val heightDp = if (render.fontScale > 1f) 1700 else 760
                    render(PreviewRenderConfig(render.name, render.widthDp, heightDp, density = 1.5f, fontScale = render.fontScale)) {
                        RenderedTheme(render) {
                            // The colours that sheet and dialog give it.
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    SettingsContent(
                                        uiState = settingsPreviewState(decimals = render.decimals),
                                        layout = render.layout,
                                        version = BuildConfigs.VERSION_NAME,
                                        onOpenPrivacyPolicy = {},
                                        onClose = {},
                                        accountRow = render.account?.let { { AccountRow(it) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }
}
