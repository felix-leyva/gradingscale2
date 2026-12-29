package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

/** One line of the supporting text. */
private val ERROR_LINE_HEIGHT = 16.dp

/**
 * Announces the error of a [field] when it appears. The text that Material draws cannot do it: it is part of the field for a
 * screen reader, and a live region on the field would read all of it on every key. What the field itself reports
 * is cut off by the next focus change, for example when the keyboard closes; a live region is not. So the
 * error lies once more over its own line, for screen readers only.
 */
@Composable
internal fun FieldErrorBox(errorText: String?, field: @Composable () -> Unit) = Box(modifier = Modifier.fillMaxWidth()) {
    field()
    if (errorText != null) {
        Spacer(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(ERROR_LINE_HEIGHT)
                .semantics {
                    text = AnnotatedString(errorText)
                    liveRegion = LiveRegionMode.Polite
                },
        )
    }
}

/** An error is silent here: the field says it as its error already, and [FieldErrorBox] announces it. */
@Composable
internal fun FieldSupportingText(text: String, isError: Boolean) =
    Text(text = text, modifier = if (isError) Modifier.clearAndSetSemantics {} else Modifier)
