package de.felixlf.gradingscale2.storage

import de.felixlf.gradingscale2.storage.StorageUtils.browserKey

/**
 * External declaration for browser localStorage API.
 */
private external object localStorage {
    fun getItem(key: String): String?
    fun setItem(key: String, value: String)
    fun removeItem(key: String)
    fun clear()
}

/**
 * Web implementation using browser localStorage. The only place that names a key to the browser.
 * Works for both JS and WasmJS targets.
 */
actual object WasmJsStorage {
    actual fun getItem(key: String): String? = localStorage.getItem(browserKey(key))

    actual fun setItem(key: String, value: String) = localStorage.setItem(browserKey(key), value)

    actual fun removeItem(key: String) = localStorage.removeItem(browserKey(key))

    actual fun clear() = localStorage.clear()
}
