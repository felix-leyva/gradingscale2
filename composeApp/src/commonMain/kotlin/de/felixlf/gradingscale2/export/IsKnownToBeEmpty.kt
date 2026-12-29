package de.felixlf.gradingscale2.export

/**
 * Whether a document the teacher picked may be deleted when nothing was written to it. The dialog creates an empty one
 * for a new name, but hands over an existing one for a name the teacher chose to replace, and both look the same. So only
 * a size which is known to be 0 allows it; [sizeInBytes] null = the provider does not tell.
 */
internal fun isKnownToBeEmpty(sizeInBytes: Long?): Boolean = sizeInBytes == 0L
