package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * [io] runs one task at a time: the desktop SQLite driver opens one connection per thread, so two overlapping writes end
 * in SQLITE_BUSY and one of them is lost. Code on [io] must therefore never block its thread on other [io] work.
 */
internal class DesktopDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main
    override val immediate: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
}
