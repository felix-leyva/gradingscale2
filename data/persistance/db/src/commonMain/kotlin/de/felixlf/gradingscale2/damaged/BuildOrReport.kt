package de.felixlf.gradingscale2.damaged

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.catch

/**
 * Keeps one damaged row from failing a whole list. [build] runs the `require`s of the models, so what counts as damaged
 * cannot drift from what their constructors accept. Those messages hold numbers only, so they are safe to report.
 */
internal inline fun <T> DamagedDataReporter.buildOrReport(
    kind: DamagedDataKind,
    id: String,
    build: () -> T,
): Option<T> =
    catch({ Some(build()) }) { error: IllegalArgumentException ->
        report(kind, id, error.message.orEmpty())
        None
    }
