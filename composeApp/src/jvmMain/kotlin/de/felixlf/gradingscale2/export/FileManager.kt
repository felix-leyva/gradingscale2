package de.felixlf.gradingscale2.export

import java.io.File

/** Why an interface: tests must open no window of the system. */
internal interface FileManager {
    val canShowFolders: Boolean

    suspend fun showFolderOf(file: File)
}
