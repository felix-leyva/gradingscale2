package de.felixlf.gradingscale2.uicomponents.uitext

import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.StringResource

/**
 * A string resource with format arguments. [args] may themselves be [UiText] and are resolved first, which is how a
 * blank name reads "Name missing" inside a sentence.
 */
data class ComposeUiText(
    val resource: StringResource,
    val args: ImmutableList<Any> = persistentListOf(),
) : UiText
