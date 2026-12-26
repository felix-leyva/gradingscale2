@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.db

/**
 * Asks the browser not to evict the data when space runs short (Firefox asks the user). The answer is ignored: without it
 * the data is kept as localStorage keeps it.
 */
internal fun requestPersistentStorage(): Unit =
    js("{ if (navigator.storage.persist) navigator.storage.persist().catch(() => {}); }")
