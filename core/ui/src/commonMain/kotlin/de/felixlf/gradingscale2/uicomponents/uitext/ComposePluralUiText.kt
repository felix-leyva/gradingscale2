package de.felixlf.gradingscale2.uicomponents.uitext

import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.PluralStringResource

/** A plural resource: [quantity] picks the form, [args] fill it (nested [UiText] resolved first, as in ComposeUiText). */
data class ComposePluralUiText(
    val resource: PluralStringResource,
    val quantity: Int,
    val args: ImmutableList<Any> = persistentListOf(),
) : UiText
