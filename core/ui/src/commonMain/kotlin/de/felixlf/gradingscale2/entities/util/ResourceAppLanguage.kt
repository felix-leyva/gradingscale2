package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.content_language
import org.jetbrains.compose.resources.getString

/** Asks the strings themselves, so it cannot name another language than the one on the screen, also with a language per app. */
class ResourceAppLanguage : AppLanguage {
    override suspend fun invoke(): String = getString(Res.string.content_language)
}
