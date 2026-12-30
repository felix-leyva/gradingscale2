package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.storage.StorageUtils
import de.felixlf.gradingscale2.storage.WasmJsStorage

/** Beside the database, which is in another storage of the same browser. A browser that blocks `localStorage` throws. */
internal class BrowserInstallationIdPlace : InstallationIdPlace {
    override suspend fun read(): String? = WasmJsStorage.getItem(StorageUtils.Keys.INSTALLATION_ID)

    /** No other tab comes in between: nothing here suspends, and only one tab at a time has the database open. */
    override suspend fun create(id: String) {
        if (read() == null) replace(id)
    }

    override suspend fun replace(id: String) = WasmJsStorage.setItem(StorageUtils.Keys.INSTALLATION_ID, id)
}
