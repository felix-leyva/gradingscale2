package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.title_status
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

private const val TITLE_MAX_LINES = 2
private const val TITLE_MAX_LINES_LARGE_FONT = 3
private const val LARGE_TITLE_FONT_SCALE = 1.3f

/** The serif title grows with the font scale up to this factor, so a word like "Evaluations" never breaks mid-word. */
private const val TITLE_MAX_FONT_SCALE = 1.5f

/**
 * Two lines that say where the user is: the serif name (22/28 phone, 24/32 desktop) and below it what is being done
 * with it. The words matter: the colour of an editing title must never be the only sign.
 *
 * A blank [title] reads "Name missing"; null shows none (loading, or the item is gone), then [context] is the heading.
 * A name longer than two lines (three above 130 % text) is cut, because the title stays while its screen scrolls;
 * screen readers get all of it. [titleMaxLines] sets another limit, where the room is scarce. [status] is the save state
 * behind the context, spoken when it changes, with [statusIcon] before it. Screen readers get [spokenStatus] instead, so that
 * words which change by themselves are not announced over what the user is doing. [titleModifier] goes to the title's own
 * text, as a screen reader must focus the node that carries the words.
 */
@Composable
fun TitleWithContext(
    title: String?,
    context: String?,
    layout: AdaptiveLayout,
    modifier: Modifier = Modifier,
    status: String? = null,
    isStatusUrgent: Boolean = false,
    statusIcon: ImageVector? = null,
    spokenStatus: String? = status,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    missingTitleColor: Color = MaterialTheme.colorScheme.error,
    contextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    titleMaxLines: Int = defaultTitleMaxLines(),
    titleModifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (title != null) {
            TitleText(title, layout, if (title.isBlank()) missingTitleColor else titleColor, titleMaxLines, titleModifier)
        }
        if (context != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ContextText(context, contextColor, if (title == null) Modifier.semantics { heading() } else Modifier)
                if (status != null) {
                    StatusText(status, spokenStatus ?: status, statusIcon, contextColor, isStatusUrgent)
                }
            }
        }
    }
}

/** "· Synced", the icon between the dot and the word. */
@Composable
private fun StatusText(status: String, spoken: String, icon: ImageVector?, color: Color, isUrgent: Boolean) {
    val spokenText = stringResource(Res.string.title_status, spoken)
    val shown = buildAnnotatedString {
        val withIcon = stringResource(Res.string.title_status, if (icon == null) status else "$ICON_PLACE $status")
        append(withIcon.substringBefore(ICON_PLACE))
        if (icon != null) {
            appendInlineContent(ICON_PLACE, alternateText = " ")
            append(withIcon.substringAfter(ICON_PLACE))
        }
    }
    Text(
        text = shown,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        fontWeight = if (isUrgent) FontWeight.Bold else null,
        inlineContent = icon?.let { mapOf(ICON_PLACE to inlineIcon(it)) }.orEmpty(),
        modifier = Modifier.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            text = AnnotatedString(spokenText)
        },
    )
}

private const val ICON_PLACE = "\u0001"

private fun inlineIcon(icon: ImageVector): InlineTextContent =
    InlineTextContent(Placeholder(1.2.em, 1.2.em, PlaceholderVerticalAlign.TextCenter)) {
        Icon(icon, contentDescription = null, modifier = Modifier.fillMaxSize())
    }

@Composable
internal fun defaultTitleMaxLines(): Int =
    if (LocalDensity.current.fontScale > LARGE_TITLE_FONT_SCALE) TITLE_MAX_LINES_LARGE_FONT else TITLE_MAX_LINES

@Composable
private fun TitleText(title: String, layout: AdaptiveLayout, color: Color, maxLines: Int, modifier: Modifier) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    val sizeFactor = cappedFontScaleFactor(TITLE_MAX_FONT_SCALE)
    Text(
        text = nameOrMissing(title),
        style = MaterialTheme.typography.titleLarge.merge(
            TextStyle(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Normal,
                fontSize = (if (isDesktop) 24.sp else 22.sp) * sizeFactor,
                lineHeight = (if (isDesktop) 32.sp else 28.sp) * sizeFactor,
                fontStyle = if (title.isBlank()) FontStyle.Italic else FontStyle.Normal,
                hyphens = Hyphens.Auto,
                lineBreak = LineBreak.Heading,
            ),
        ),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun ContextText(text: String, color: Color, modifier: Modifier, fontWeight: FontWeight? = null) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = color,
    fontWeight = fontWeight,
    modifier = modifier,
)

@Composable
private fun TitleWithContextPreview(darkTheme: Boolean, layout: AdaptiveLayout) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("Term 1 oral", "Spanish oral exam of the first term, all classes of year 9", "", null).forEach { title ->
                TitleWithContext(title = title, context = "Class 9b · 4 of 11 students done", layout = layout)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun TitleWithContextPhonePreview() = TitleWithContextPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 840)
@Composable
private fun TitleWithContextDesktopDarkPreview() = TitleWithContextPreview(darkTheme = true, layout = AdaptiveLayout.Desktop)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun TitleWithContextHugeFontPreview() = TitleWithContextPreview(darkTheme = false, layout = AdaptiveLayout.Phone)
