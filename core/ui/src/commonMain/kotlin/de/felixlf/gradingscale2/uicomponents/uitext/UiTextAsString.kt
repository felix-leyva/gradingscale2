package de.felixlf.gradingscale2.uicomponents.uitext

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Resolves the text in composition. Nested [UiText] arguments are resolved first, so "Name missing" also works inside
 * a sentence here. An implementation this resolver does not know fails fast, naming its type, at any nesting level:
 * showing nothing would hide a missing branch.
 */
@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Dynamic -> value
    is ComposeUiText -> stringResource(resource, *args.resolvedInComposition())
    is ComposePluralUiText -> pluralStringResource(resource, quantity, *args.resolvedInComposition())
    else -> error("Unknown UiText implementation: ${this::class.simpleName}")
}

@Composable
private fun ImmutableList<Any>.resolvedInComposition(): Array<Any> =
    map { argument -> if (argument is UiText) argument.asString() else argument }.toTypedArray()
