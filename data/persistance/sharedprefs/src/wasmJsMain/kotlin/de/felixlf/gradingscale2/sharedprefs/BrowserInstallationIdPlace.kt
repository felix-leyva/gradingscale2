package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.storage.StorageUtils
import de.felixlf.gradingscale2.storage.WasmJsStorage

/** Beside the database, which is in another storage of the same browser. A browser that blocks `localStorage` throws. */
internal class BrowserInstallationIdPlace : InstallationIdPlace {
    override suspend fun read(): String? = WasmJsStorage.getItem(StorageUtils.Keys.INSTALLATION_ID)

    override suspend fun write(id: String) = WasmJsStorage.setItem(StorageUtils.Keys.INSTALLATION_ID, id)
}
