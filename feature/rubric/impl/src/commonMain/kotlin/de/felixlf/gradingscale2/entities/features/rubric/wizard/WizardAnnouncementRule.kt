package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome

/** Copied stays silent: every text is still there, and the teacher comes to the descriptors in a later step. */
internal fun ScaleChangeOutcome.isAnnouncedInWizard(): Boolean = when (this) {
    is ScaleChangeOutcome.DescriptorsJoined,
    is ScaleChangeOutcome.DescriptorsGathered,
    ScaleChangeOutcome.DescriptorsRestored,
    -> true
    ScaleChangeOutcome.DescriptorsCopied,
    ScaleChangeOutcome.LevelsUnchanged,
    ScaleChangeOutcome.NoDescriptors,
    -> false
}
