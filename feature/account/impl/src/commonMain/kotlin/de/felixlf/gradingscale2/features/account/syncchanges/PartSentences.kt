package de.felixlf.gradingscale2.features.account.syncchanges

import org.jetbrains.compose.resources.StringResource

/** What is said of a part of a combined rubric: it came from the other device, it stayed as it is here, or some of each. */
internal data class PartSentences(val taken: StringResource, val kept: StringResource, val both: StringResource)
