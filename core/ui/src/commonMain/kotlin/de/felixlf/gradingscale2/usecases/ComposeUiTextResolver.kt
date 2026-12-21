package de.felixlf.gradingscale2.usecases

import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.uicomponents.uitext.resolveString

internal class ComposeUiTextResolver : UiTextResolver {
    override suspend fun resolve(text: UiText): String = text.resolveString()
}
