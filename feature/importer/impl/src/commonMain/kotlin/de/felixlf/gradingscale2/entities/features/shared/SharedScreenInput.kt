package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId

/** What the teacher typed and opened on the screen, apart from the search and the preview themselves. */
internal data class SharedScreenInput(val query: String, val showsDescriptors: Boolean, val awaitingRules: ShareId?)
