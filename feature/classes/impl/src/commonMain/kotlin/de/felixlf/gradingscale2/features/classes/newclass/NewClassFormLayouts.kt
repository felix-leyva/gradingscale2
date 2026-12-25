package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_close_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_new_class_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_cancel
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import org.jetbrains.compose.resources.stringResource

/*
 * The two windows of the New class body (boards 51 / 64), out of NewClassFormContent to keep it short: the phone sheet
 * scrolls its fields above a fixed full-width Create button, which gives way to them while the keyboard leaves no room;
 * the desktop dialog ends with Cancel + Create.
 */

@Composable
internal fun NewClassPhoneForm(
    createLabel: String,
    canCreate: Boolean,
    onCreate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
    fields: @Composable () -> Unit,
    room: KeyboardRoom = currentKeyboardRoom(),
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (room != KeyboardRoom.FieldOnly) PhoneTitleRow(onClose = onClose)
        Column(
            modifier = Modifier.weight(
                1f,
                fill = false,
            ).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { fields() }
        if (room == KeyboardRoom.Full) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Button(
                onClick = onCreate,
                enabled = canCreate,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(text = createLabel, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun PhoneTitleRow(onClose: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        FormTitle(modifier = Modifier.weight(1f))
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.classes_close_cd))
        }
    }
}

@Composable
internal fun NewClassDesktopForm(
    createLabel: String,
    canCreate: Boolean,
    onCreate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
    fields: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FormTitle()
        fields()
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(
                onClick = onClose,
                modifier = Modifier.heightIn(min = 40.dp),
            ) { Text(stringResource(Res.string.rubric_editor_delete_cancel)) }
            Button(
                onClick = onCreate,
                enabled = canCreate,
                modifier = Modifier.heightIn(min = 40.dp),
                contentPadding = PaddingValues(horizontal = 24.dp),
            ) {
                Text(text = createLabel)
            }
        }
    }
}

@Composable
private fun FormTitle(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.classes_new_class_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal),
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun NewClassFormLayoutPreview(
    darkTheme: Boolean,
    isDesktop: Boolean,
    room: KeyboardRoom = KeyboardRoom.Full,
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (isDesktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        val fields: @Composable () -> Unit = { Text(text = "Fields", style = MaterialTheme.typography.bodyLarge) }
        if (isDesktop) {
            NewClassDesktopForm(
                createLabel = "Create class",
                canCreate = true,
                onCreate = {},
                onClose = {},
                modifier = Modifier,
                fields = fields,
            )
        } else {
            NewClassPhoneForm(createLabel = "Create with 6 students", canCreate = false, onCreate = {
            }, onClose = {}, modifier = Modifier, room = room, fields = fields)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun NewClassPhoneFormPreview() = NewClassFormLayoutPreview(darkTheme = false, isDesktop = false)

@Preview(widthDp = 592)
@Composable
private fun NewClassPhoneFormShortPreview() =
    NewClassFormLayoutPreview(darkTheme = false, isDesktop = false, room = KeyboardRoom.Short)

@Preview(widthDp = 560)
@Composable
private fun NewClassDesktopFormDarkPreview() = NewClassFormLayoutPreview(darkTheme = true, isDesktop = true)
