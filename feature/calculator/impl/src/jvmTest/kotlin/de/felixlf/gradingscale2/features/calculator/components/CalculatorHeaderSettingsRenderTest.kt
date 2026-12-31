package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.LocalSettingsMark
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.AccountWarningMark
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.test.Test

/**
 * The header with "?" and gear on phones, mostly in German (#396), also with the mark of the account (#446); renders only
 * when PREVIEW_OUTPUT_DIR is set.
 */
class CalculatorHeaderSettingsRenderTest {
    private data class Render(
        val widthDp: Int,
        val fontScale: Float = 1f,
        val dark: Boolean = false,
        val hasScale: Boolean = true,
        val language: String = "de",
        val mark: AccountIndicator? = null,
    ) {
        val name = listOfNotNull(
            "calculator-header-$widthDp-$language-${(fontScale * 100).toInt()}",
            "no-scale".takeUnless { hasScale },
            mark?.name?.lowercase(),
            if (dark) "dark" else "light",
        ).joinToString(separator = "-", postfix = ".png")
    }

    private val renders = listOf(320, 360, 390).flatMap { width -> listOf(1f, 1.3f, 2f).map { Render(width, it) } } +
        Render(390, dark = true) +
        Render(390, hasScale = false) +
        Render(390, fontScale = 1.3f, hasScale = false) +
        Render(360, hasScale = false, language = "es") +
        Render(320, hasScale = false, language = "en")

    private val rendersWithMark = listOf(
        Render(390, mark = AccountIndicator.Expired),
        Render(390, dark = true, mark = AccountIndicator.Expired),
        Render(390, mark = AccountIndicator.ToLookAt),
        Render(320, fontScale = 2f, mark = AccountIndicator.Expired),
    )

    @Test
    fun renderPreviews() = render("issue-396", renders)

    @Test
    fun renderPreviewsWithTheMark() = render("issue-446", rendersWithMark)

    private fun render(subdir: String, renders: List<Render>) {
        val before = Locale.getDefault()
        try {
            ComposePreviewRenderer.renderIfEnabled(subdir = subdir) {
                renders.forEach { render ->
                    Locale.setDefault(Locale.forLanguageTag(render.language))
                    render(PreviewRenderConfig(render.name, render.widthDp, 190, density = 1.5f, render.fontScale)) { Header(render) }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun Header(render: Render) = AppTheme(darkTheme = render.dark) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
            CompositionLocalProvider(LocalSettingsMark provides render.mark?.let { { AccountWarningMark(it) } }) {
                CalculatorHeader(
                    isListPaneVisible = false,
                    items = persistentListOf(GradeScaleNameAndId(name = "Noten 1 bis 6", id = "1")),
                    selectedItemId = "1".takeIf { render.hasScale },
                    hasSelectedGradeScale = render.hasScale,
                    onSelectionChange = {},
                    onOpenSettings = {},
                )
            }
        }
    }
}
