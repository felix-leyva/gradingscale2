package de.felixlf.gradingscale2.features.account.syncchanges

import org.jetbrains.compose.resources.StringResource

/**
 * What is said of a part of a combined rubric: it came from the other device, it stayed as it is here, or [both]. Only
 * descriptors are mixed by one merge; any other part is in both after two merges before an "OK", so it asks to check.
 */
internal data class PartSentences(val taken: StringResource, val kept: StringResource, val both: StringResource)
