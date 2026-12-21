package de.felixlf.gradingscale2.uicomponents.uitext

import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

/** Short form for feature text providers: `uiTextOf(Res.string.x, name)`. */
fun uiTextOf(resource: StringResource, vararg args: Any): UiText = ComposeUiText(resource, persistentListOf(*args))

/** Short form for plurals: `uiTextOf(Res.plurals.x, count, count, name)`. */
fun uiTextOf(resource: PluralStringResource, quantity: Int, vararg args: Any): UiText =
    ComposePluralUiText(resource, quantity, persistentListOf(*args))
