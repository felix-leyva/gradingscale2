@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.db

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Makes this tab the only one that uses the database, until the tab goes away: the lock is never released, and closing,
 * reloading or crashing the tab frees it. A second tab waits here, so it then reads the latest data; [onBusy] runs once
 * if it has to wait. False if the browser refuses the lock (no Web Locks, as without https).
 */
internal suspend fun acquireDatabaseTabLock(onBusy: () -> Unit): Boolean =
    suspendCancellableCoroutine { continuation ->
        requestTabLock(onBusy) { isHeld -> continuation.resume(isHeld) }
    }

private fun requestTabLock(onBusy: () -> Unit, onResult: (Boolean) -> Unit): Unit =
    js(
        """{
            const hold = () => { onResult(true); return new Promise(() => {}); };
            const refused = () => onResult(false);
            try {
                navigator.locks.request('gradingscale-db', { ifAvailable: true }, lock => {
                    if (lock) return hold();
                    onBusy();
                    navigator.locks.request('gradingscale-db', hold).catch(refused);
                }).catch(refused);
            } catch (error) {
                refused();
            }
        }""",
    )
