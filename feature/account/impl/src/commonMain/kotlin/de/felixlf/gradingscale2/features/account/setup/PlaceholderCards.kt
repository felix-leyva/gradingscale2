package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** Where the list will be. They say nothing, so a screen reader passes them by. */
@Composable
internal fun PlaceholderCards() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = CARD_MAX_WIDTH).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(PLACEHOLDERS) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Bar(widthFraction = 0.45f, height = 14)
                        Bar(widthFraction = 0.75f, height = 10)
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(widthFraction: Float, height: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(widthFraction).height(height.dp),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {}
}

private const val PLACEHOLDERS = 3

@Preview(widthDp = 390)
@Composable
private fun PlaceholderCardsPreview() = AppTheme(darkTheme = false) { Surface { PlaceholderCards() } }
