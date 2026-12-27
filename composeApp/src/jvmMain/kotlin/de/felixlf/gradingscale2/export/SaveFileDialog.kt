package de.felixlf.gradingscale2.export

import java.io.File

/** Why an interface: a native dialog cannot be answered by a test. */
internal fun interface SaveFileDialog {
    /** [folder] is where it starts, null = where the system likes. The answer null = cancelled. */
    suspend operator fun invoke(suggestedName: String, folder: File?): File?
}
