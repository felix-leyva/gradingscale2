package de.felixlf.gradingscale2.export

import java.io.File

/** Why an interface: a native dialog cannot be answered by a test. */
internal fun interface SaveFileDialog {
    /** Null = cancelled. */
    suspend operator fun invoke(suggestedName: String): File?
}
