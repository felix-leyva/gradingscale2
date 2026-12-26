package de.felixlf.gradingscale2.sharedprefs

import io.github.xxfast.kstore.Codec

/**
 * Runs [afterWrite] once the delegate has written. KStore replaces the file on each save, which drops
 * per-file attributes (the iOS backup exclusion), so they must be set again.
 */
internal class AfterWriteCodec<T : Any>(
    private val delegate: Codec<T>,
    private val afterWrite: () -> Unit,
) : Codec<T> {
    override suspend fun encode(value: T?) {
        delegate.encode(value)
        afterWrite()
    }

    override suspend fun decode(): T? = delegate.decode()
}
