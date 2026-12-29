package de.felixlf.gradingscale2.utils

import kotlin.js.ExperimentalWasmJsInterop

actual fun deviceDecimalSeparator(): Char = decimalSeparatorJs().firstOrNull() ?: '.'

@OptIn(ExperimentalWasmJsInterop::class)
private fun decimalSeparatorJs(): String = js(
    "(new Intl.NumberFormat().formatToParts(1.5).find((part) => part.type === 'decimal') || { value: '.' }).value",
)
