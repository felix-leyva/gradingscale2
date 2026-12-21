package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.theme.AppTheme

private val VALUE_COLUMN_WIDTH = 56.dp

/** 16/24 body of the calculation sheet: criterion names. Shared by the rows and the sheet so both stay in step. */
@Composable
internal fun calculationBodyStyle(): TextStyle = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontSize = 16.sp, lineHeight = 24.sp))

/** 12/16 secondary lines of the calculation sheet (results per main, provisional note, grade label). */
@Composable
internal fun calculationSmallStyle(): TextStyle = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp))

/** One end-aligned value cell ("× 30%", "= 27 pts"); the minimum width keeps the column labels above it aligned. */
@Composable
internal fun CalculationValueText(text: String, style: TextStyle, color: Color) {
    Text(text = text, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = VALUE_COLUMN_WIDTH))
}

@Preview
@Composable
private fun CalculationValueTextPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CalculationValueText(text = "× 30%", style = calculationBodyStyle(), color = MaterialTheme.colorScheme.onSurface)
    }
}
