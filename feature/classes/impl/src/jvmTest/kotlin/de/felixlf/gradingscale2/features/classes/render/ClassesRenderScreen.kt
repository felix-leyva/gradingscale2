package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.runtime.Composable

/** One rendered screen or body: its file name stem, its frame and the variants it is rendered in. */
internal class ClassesRenderScreen(
    val name: String,
    val frame: ClassesRenderFrame,
    val variants: List<ClassesRenderVariant>,
    val content: @Composable () -> Unit,
)
