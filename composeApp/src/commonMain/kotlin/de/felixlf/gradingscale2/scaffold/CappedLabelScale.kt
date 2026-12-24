package de.felixlf.gradingscale2.scaffold

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private const val MAX_LABEL_FONT_SCALE = 1.3f

/** Larger labels would not fit the fixed size of bar and rail. The spoken names do not depend on it. */
@Composable
internal fun CappedLabelScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val capped = Density(density = density.density, fontScale = density.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped, content = content)
}
