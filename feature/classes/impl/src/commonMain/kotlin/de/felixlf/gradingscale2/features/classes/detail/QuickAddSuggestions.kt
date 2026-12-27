package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_in_no_class
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_new_row
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_new_row_blocked
import de.felixlf.gradingscale2.core.ui.resources.classes_suggestion_add
import de.felixlf.gradingscale2.core.ui.resources.classes_suggestion_meta
import de.felixlf.gradingscale2.entities.features.classes.detail.QuickAddHint
import de.felixlf.gradingscale2.entities.features.classes.detail.SuggestionItem
import de.felixlf.gradingscale2.features.classes.components.InitialsAvatar
import de.felixlf.gradingscale2.features.classes.components.cappedFontScaledSize
import de.felixlf.gradingscale2.features.classes.components.disabledButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** A stored non-member (board 53): avatar, name, "9a · Spanish club · already a student", trailing "Add". */
@Composable
internal fun SuggestionRow(item: SuggestionItem, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val classes = item.classesText ?: stringResource(Res.string.classes_in_no_class)
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(8.dp))
            .leaveFocusOnPress()
            .clickable(role = Role.Button, onClick = onAdd)
            .padding(start = 4.dp, top = 4.dp, end = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // At 200 % the avatar and a trailing "Add" leave the meta a few letters per line (words break mid-word): the
        // decorative avatar is dropped and "Add" goes under the meta.
        val addBelow = isLargeFontScale()
        if (!addBelow) InitialsAvatar(initials = item.initials)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = nameOrMissing(item.name), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(Res.string.classes_suggestion_meta, classes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (addBelow) AddLabel(modifier = Modifier.padding(top = 4.dp))
        }
        if (!addBelow) AddLabel()
    }
}

@Composable
private fun AddLabel(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.classes_suggestion_add),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

/** "Add “So” as a new student"; inert with "“So” is already in 9b" while a member has exactly that name. */
@Composable
internal fun NewStudentRow(query: String, className: String, isBlocked: Boolean, onAddNew: () -> Unit, modifier: Modifier = Modifier) {
    val trimmed = query.trim()
    val color = if (isBlocked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(8.dp))
            .leaveFocusOnPress()
            .then(if (isBlocked) Modifier.disabledButton() else Modifier.clickable(role = Role.Button, onClick = onAddNew))
            .padding(start = 4.dp, top = 4.dp, end = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ringColor = MaterialTheme.colorScheme.outline
        Box(
            // Dashed ring (board 53): this row creates a student, the solid avatars above are existing ones.
            modifier = Modifier.size(cappedFontScaledSize(36.dp)).drawBehind {
                val stroke = 1.dp.toPx()
                drawCircle(
                    color = ringColor,
                    radius = (size.minDimension - stroke) / 2f,
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                )
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Text(
            text = if (isBlocked) {
                stringResource(Res.string.classes_quick_add_new_row_blocked, trimmed, nameOrMissing(className))
            } else {
                stringResource(Res.string.classes_quick_add_new_row, trimmed)
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = color,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 12/16 line under the field; "Already in 9b." in the warning colour. */
@Composable
internal fun QuickAddHintText(hint: QuickAddHint, isDesktop: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = quickAddHintText(hint, isDesktop),
        style = MaterialTheme.typography.bodySmall,
        color = if (hint is QuickAddHint.AlreadyInClass) MaterialTheme.rubricColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun QuickAddSuggestionsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column(modifier = Modifier.padding(8.dp)) {
            SuggestionRow(item = SuggestionItem("sofia", "Sofia Wolf", "SW", "9a · Spanish club"), onAdd = {})
            SuggestionRow(item = SuggestionItem("tim", "Tim Krüger", "TK", null), onAdd = {})
            NewStudentRow(query = "So", className = "9b", isBlocked = false, onAddNew = {})
            NewStudentRow(query = "jonas weber", className = "9b", isBlocked = true, onAddNew = {})
            QuickAddHintText(hint = QuickAddHint.AddsNew, isDesktop = false)
            QuickAddHintText(hint = QuickAddHint.AlreadyInClass("9b"), isDesktop = false)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun QuickAddSuggestionsLightPreview() = QuickAddSuggestionsPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun QuickAddSuggestionsDarkPreview() = QuickAddSuggestionsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun QuickAddSuggestionsHugeFontPreview() = QuickAddSuggestionsPreview(darkTheme = false)
