package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedGradeItemCard
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import java.util.Locale
import kotlin.test.Test

/** The card of a partial grade (#418); renders only when PREVIEW_OUTPUT_DIR is set. */
class WeightedGradeItemCardRenderTest {
    @Test
    fun renderPreviews() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            ComposePreviewRenderer.renderIfEnabled(subdir = "issue-418") {
                listOf(320, 411).forEach { widthDp ->
                    listOf(1f, 2f).forEach { fontScale ->
                        listOf(false, true).forEach { dark ->
                            val name = "cards-$widthDp-de-${(fontScale * 100).toInt()}-${if (dark) "dark" else "light"}.png"
                            val heightDp = if (fontScale > 1f) 600 else 320
                            render(PreviewRenderConfig(name, widthDp, heightDp, density = 1.5f, fontScale)) { Cards(dark) }
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun Cards(dark: Boolean) = CompositionLocalProvider(LocalDecimalSeparator provides ',') {
        AppTheme(darkTheme = dark) {
            Column(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                WeightedGradeItemCard(
                    item = WeightedGradeItemCardFixture.short,
                    totalWeight = WeightedGradeItemCardFixture.SHORT_TOTAL_WEIGHT,
                    onEditClick = {},
                    onDeleteClick = {},
                )
                WeightedGradeItemCard(
                    item = WeightedGradeItemCardFixture.long,
                    totalWeight = WeightedGradeItemCardFixture.LONG_TOTAL_WEIGHT,
                    onEditClick = {},
                    onDeleteClick = {},
                )
            }
        }
    }
}
