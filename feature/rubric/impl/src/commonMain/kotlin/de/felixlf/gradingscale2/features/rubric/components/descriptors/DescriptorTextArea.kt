package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private val BORDER_WIDTH = 1.dp
private const val DASH_LENGTH_PX = 8f
private const val DASH_GAP_PX = 6f

/**
 * Multi-line input owning TextFieldState sync (CriterionNameField pattern): external value changes are pushed in,
 * and user edits go out via snapshotFlow + distinctUntilChanged + drop(1), so the initial value is never echoed back
 * as an edit. Empty = dashed border (the design's "not written yet" cue), filled = solid. Newlines are allowed: a
 * descriptor is free text, unlike a criterion name. [focusRequested] focuses the field once and scrolls it into view
 * in every scrolling parent (wizard "Fill in"), then reports [onFocusRequested] so the host can clear its request.
 */
@Composable
internal fun DescriptorTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    style: DescriptorTextAreaStyle,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    focusRequested: Boolean = false,
    onFocusRequested: () -> Unit = {},
) {
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val focusRequester = remember { FocusRequester() }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val latestOnFocusRequested by rememberUpdatedState(onFocusRequested)

    LaunchedEffect(focusRequested) {
        if (focusRequested) {
            focusRequester.requestFocus()
            bringIntoViewRequester.bringIntoView()
            latestOnFocusRequested()
        }
    }

    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .collect { updated -> latestOnValueChange(updated) }
    }

    val colorScheme = MaterialTheme.colorScheme
    val currentText = textFieldState.text
    // Blank text counts as not written (DescriptorResolver falls back), so it keeps the dashed "empty" look.
    val isEmpty = currentText.isBlank()
    val textStyle = textStyleFor(style).copy(color = colorScheme.onSurface)
    val fieldShape = RoundedCornerShape(style.cornerRadius)
    BasicTextField(
        state = textFieldState,
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .focusRequester(focusRequester)
            .semantics { contentDescription?.let { this.contentDescription = it } },
        textStyle = textStyle,
        lineLimits = TextFieldLineLimits.MultiLine(),
        cursorBrush = SolidColor(colorScheme.primary),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = style.minHeight)
                    .clip(fieldShape)
                    .background(backgroundFor(style, isEmpty))
                    .fieldBorder(color = borderColorFor(style, isEmpty), cornerRadius = style.cornerRadius, dashed = isEmpty)
                    .padding(horizontal = style.horizontalPadding, vertical = style.verticalPadding),
                contentAlignment = Alignment.TopStart,
            ) {
                if (currentText.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun textStyleFor(style: DescriptorTextAreaStyle): TextStyle = when (style) {
    DescriptorTextAreaStyle.Sheet -> MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp)
    DescriptorTextAreaStyle.Cell -> MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
private fun backgroundFor(style: DescriptorTextAreaStyle, isEmpty: Boolean): Color =
    if (style == DescriptorTextAreaStyle.Cell && isEmpty) MaterialTheme.colorScheme.background else MaterialTheme.rubricColors.raisedCard

/** Written cells drop their border so a filled table reads as text, not as a form (design). */
@Composable
private fun borderColorFor(style: DescriptorTextAreaStyle, isEmpty: Boolean): Color =
    if (style == DescriptorTextAreaStyle.Cell && !isEmpty) Color.Transparent else MaterialTheme.colorScheme.outline

/** Drawn by hand because Modifier.border has no dash option. */
private fun Modifier.fieldBorder(color: Color, cornerRadius: Dp, dashed: Boolean): Modifier = drawBehind {
    val strokeWidth = BORDER_WIDTH.toPx()
    val inset = strokeWidth / 2
    val radius = cornerRadius.toPx() - inset
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - strokeWidth, size.height - strokeWidth),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(
            width = strokeWidth,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(DASH_LENGTH_PX, DASH_GAP_PX)) else null,
        ),
    )
}

@Composable
private fun DescriptorTextAreaPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column(modifier = Modifier.padding(12.dp).width(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DescriptorTextArea(
                value = "",
                onValueChange = {},
                placeholder = "Empty: grading shows “2”",
                style = DescriptorTextAreaStyle.Sheet,
            )
            DescriptorTextArea(
                value = "Accents placed as expected;\nfew slips.",
                onValueChange = {},
                placeholder = "",
                style = DescriptorTextAreaStyle.Sheet,
            )
            DescriptorTextArea(
                value = "",
                onValueChange = {},
                placeholder = "Empty: grading shows “3”",
                style = DescriptorTextAreaStyle.Cell,
            )
            DescriptorTextArea(
                value = "Mostly correct accents.",
                onValueChange = {},
                placeholder = "",
                style = DescriptorTextAreaStyle.Cell,
            )
        }
    }
}

@Preview
@Composable
private fun DescriptorTextAreaLightPreview() = DescriptorTextAreaPreview(darkTheme = false)

@Preview
@Composable
private fun DescriptorTextAreaDarkPreview() = DescriptorTextAreaPreview(darkTheme = true)
