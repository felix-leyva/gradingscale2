package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSheetDefaults

/** Themed backdrop plus the hand-made window of [frame] around [content] (RubricA11yFrameContent precedent). */
@Composable
internal fun ClassesRenderFrameContent(
    frame: ClassesRenderFrame,
    variant: ClassesRenderVariant,
    content: @Composable () -> Unit,
) = AppTheme(darkTheme = variant.darkTheme) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (frame) {
            ClassesRenderFrame.Screen -> content()
            ClassesRenderFrame.PhoneSheet -> Box(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(max = variant.heightDp.dp - AppSheetDefaults.MinTopInset),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    content = content,
                )
            }
            is ClassesRenderFrame.DesktopDialog -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = frame.maxWidthDp.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = content,
                )
            }
        }
    }
}
