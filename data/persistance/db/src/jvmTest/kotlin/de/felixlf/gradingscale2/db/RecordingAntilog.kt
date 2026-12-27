package de.felixlf.gradingscale2.db

import io.github.aakira.napier.Antilog
import io.github.aakira.napier.LogLevel

internal class RecordingAntilog : Antilog() {
    val lines = mutableListOf<String>()

    override fun performLog(priority: LogLevel, tag: String?, throwable: Throwable?, message: String?) {
        synchronized(lines) { lines += "$message ${throwable?.stackTraceToString().orEmpty()}" }
    }
}
