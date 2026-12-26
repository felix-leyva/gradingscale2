@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.db

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Whether this browser can hold the database: Web Locks and the Origin Private File System exist (both need https or
 * localhost), and a worker can open a synchronous access handle there, as the SQLite driver does. Without this check
 * the driver hangs or fails late, e.g. in a Firefox private window.
 */
internal suspend fun canStoreDatabase(): Boolean =
    hasStorageApis() && suspendCancellableCoroutine { continuation ->
        probeSyncAccessHandle { isUsable -> continuation.resume(isUsable) }
    }

private fun hasStorageApis(): Boolean =
    js("!!(globalThis.navigator && navigator.locks && navigator.storage && navigator.storage.getDirectory)")

/** Answers false after 10 seconds, so that a browser that never answers still gets a message. */
private fun probeSyncAccessHandle(onResult: (Boolean) -> Unit): Unit =
    js(
        """{
            let worker = null;
            let url = null;
            let answered = false;
            const answer = isUsable => {
                if (answered) return;
                answered = true;
                if (worker) worker.terminate();
                if (url) URL.revokeObjectURL(url);
                onResult(isUsable);
            };
            const source = `onmessage = async () => {
                try {
                    const root = await navigator.storage.getDirectory();
                    const file = await root.getFileHandle('gradingscale-probe', { create: true });
                    const handle = await file.createSyncAccessHandle();
                    handle.close();
                    await root.removeEntry('gradingscale-probe');
                    postMessage(true);
                } catch (error) {
                    postMessage(false);
                }
            };`;
            try {
                url = URL.createObjectURL(new Blob([source], { type: 'text/javascript' }));
                worker = new Worker(url);
                worker.onmessage = message => answer(message.data === true);
                worker.onerror = () => answer(false);
                worker.postMessage(null);
                setTimeout(() => answer(false), 10000);
            } catch (error) {
                answer(false);
            }
        }""",
    )
