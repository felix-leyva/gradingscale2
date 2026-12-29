package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.DarkTitleBehindStatusBar
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * Coloured title of everything that is edited: rubric, new rubric, class. As the top of a screen
 * ([isTopOfScreen]) its colour also fills the status bar, so it takes the top and side insets itself, and the
 * system's icons turn light. The screen below it uses [belowEditingTopBar]. As the title of a pane it does neither.
 *
 * While the keyboard leaves little [room], it is the name in one line or only the colour behind the status bar.
 */
@Composable
fun EditingTopBar(
    title: String?,
    context: String,
    layout: AdaptiveLayout,
    modifier: Modifier = Modifier,
    status: String? = null,
    isStatusUrgent: Boolean = false,
    statusIcon: ImageVector? = null,
    spokenStatus: String? = status,
    isTopOfScreen: Boolean = true,
    room: KeyboardRoom = currentKeyboardRoom(),
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.rubricColors.editing
    val isDesktop = layout == AdaptiveLayout.Desktop
    val isFull = room == KeyboardRoom.Full
    if (isTopOfScreen) DarkTitleBehindStatusBar()
    Surface(modifier = modifier.fillMaxWidth(), color = colors.container, contentColor = colors.onContainer) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(if (isTopOfScreen) topBarInsets() else WindowInsets(0))
                .heightIn(min = room.titleMinHeight())
                .padding(horizontal = if (isDesktop) 16.dp else 4.dp, vertical = if (isFull) 8.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isDesktop) 8.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The empty row still fills the status bar with the colour that its light icons need.
            if (room != KeyboardRoom.FieldOnly) {
                navigationIcon?.invoke()
                TitleWithContext(
                    title = title,
                    // Without a name the context is the heading.
                    context = context.takeIf { isFull || title == null },
                    layout = layout,
                    status = status,
                    isStatusUrgent = isStatusUrgent,
                    statusIcon = statusIcon,
                    spokenStatus = spokenStatus,
                    titleColor = colors.onContainer,
                    missingTitleColor = colors.onContainer,
                    contextColor = colors.onContainer,
                    titleMaxLines = if (isFull) defaultTitleMaxLines() else 1,
                    // Without an arrow the title starts at the pane's 24 dp content edge.
                    modifier = Modifier.weight(1f).padding(start = if (navigationIcon == null) 8.dp else 4.dp, end = 8.dp),
                )
                actions()
            }
        }
    }
}

private fun KeyboardRoom.titleMinHeight(): Dp = when (this) {
    KeyboardRoom.Full -> 64.dp
    KeyboardRoom.Short -> 48.dp
    KeyboardRoom.FieldOnly -> 0.dp
}

/** 48 dp icon of a title, in the title's own content colour. */
@Composable
fun TitleIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}

/** The side insets, which a screen with an [EditingTopBar] gets unpadded so that the title can reach the edges. */
@Composable
fun Modifier.belowEditingTopBar(): Modifier =
    windowInsetsPadding(ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal))

@Composable
private fun topBarInsets(): WindowInsets =
    ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
private fun EditingTopBarPreview(
    darkTheme: Boolean,
    layout: AdaptiveLayout,
    room: KeyboardRoom = KeyboardRoom.Full,
) = AppTheme(darkTheme = darkTheme) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Oral exam", "Spanish oral exam of the first term, all classes of year 9", "", null).forEach { title ->
            EditingTopBar(
                title = title,
                context = "Editing rubric",
                layout = layout,
                status = if (title.isNullOrBlank()) "Not saved" else "Saved",
                isStatusUrgent = title.isNullOrBlank(),
                room = room,
                navigationIcon = { TitleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back to rubrics", onClick = {}) },
                actions = { TitleIconButton(Icons.Rounded.MoreVert, "More actions", onClick = {}) },
            )
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun EditingTopBarPhonePreview() = EditingTopBarPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 360)
@Composable
private fun EditingTopBarPhoneDarkPreview() = EditingTopBarPreview(darkTheme = true, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 1152)
@Composable
private fun EditingTopBarDesktopPreview() = EditingTopBarPreview(darkTheme = false, layout = AdaptiveLayout.Desktop)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditingTopBarHugeFontPreview() = EditingTopBarPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 640, fontScale = 2f)
@Composable
private fun EditingTopBarShortHugeFontPreview() =
    EditingTopBarPreview(darkTheme = false, layout = AdaptiveLayout.Phone, room = KeyboardRoom.Short)
