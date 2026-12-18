package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

@Composable
internal fun CriterionRowContainer(
    backgroundColor: Color,
    isDragging: Boolean,
    isDropTarget: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isDragging) 0.5f else 1f)
            .background(backgroundColor)
            .then(
                if (isDropTarget) {
                    Modifier.border(width = 2.dp, color = colorScheme.primary)
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

@Preview
@Composable
private fun CriterionRowContainerLightPreview() = AppTheme(darkTheme = false) {
    CriterionRowContainer(
        backgroundColor = MaterialTheme.rubricColors.raisedCard,
        isDragging = false,
        isDropTarget = true,
    ) {
        Text(
            text = "Drop target row",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview
@Composable
private fun CriterionRowContainerDarkPreview() = AppTheme(darkTheme = true) {
    CriterionRowContainer(
        backgroundColor = MaterialTheme.rubricColors.raisedCard,
        isDragging = true,
        isDropTarget = false,
    ) {
        Text(
            text = "Dragged row",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp),
        )
    }
}
