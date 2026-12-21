package de.felixlf.gradingscale2.uicomponents.uitext

import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * Resolves the text outside composition (snackbars). Nested [UiText] arguments are resolved recursively before the
 * resource is loaded; an unknown implementation fails fast, naming its type, at any nesting level (same rule as
 * [asString]).
 */
suspend fun UiText.resolveString(): String = when (this) {
    is UiText.Dynamic -> value
    is ComposeUiText -> getString(resource, *args.resolvedArguments())
    is ComposePluralUiText -> getPluralString(resource, quantity, *args.resolvedArguments())
    else -> error("Unknown UiText implementation: ${this::class.simpleName}")
}

private suspend fun ImmutableList<Any>.resolvedArguments(): Array<Any> =
    map { argument -> if (argument is UiText) argument.resolveString() else argument }.toTypedArray()
