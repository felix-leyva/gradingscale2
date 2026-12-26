package de.felixlf.gradingscale2.secrets

import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Keychains can wait for an unlock dialog forever and native bindings can fail to link; neither may
 * hang or crash the app. A call which runs out of time is abandoned on its daemon thread.
 */
internal class TimedKeyProtector(
    private val delegate: KeyProtector,
    private val timeout: Duration = 5.seconds,
) : KeyProtector {
    override val protection: KeyProtection = delegate.protection

    override fun load(): KeyLookup = within(KeyLookup.Unavailable) { delegate.load() }

    override fun save(key: ByteArray): Boolean = within(false) { delegate.save(key) }

    private fun <T> within(fallback: T, call: () -> T): T {
        val task = FutureTask(call)
        thread(isDaemon = true, name = "key-protector") { task.run() }
        return try {
            task.get(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            fallback
        } catch (_: ExecutionException) {
            fallback
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            fallback
        }
    }
}
