package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalWasmJsInterop::class)
private fun reloadPage(): Unit = js("window.location.reload()")

/** A reload gets the deployed version. */
@Composable
internal actual fun rememberOpenAppUpdate(): (() -> Unit)? = remember { { reloadPage() } }
