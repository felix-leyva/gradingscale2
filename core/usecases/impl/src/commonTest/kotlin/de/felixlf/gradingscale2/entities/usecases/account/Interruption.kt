package de.felixlf.gradingscale2.entities.usecases.account

/** What goes wrong at the write or request number [at], counted over everything a deletion does. */
internal class Interruption(private val at: Int, private val kind: Kind) {
    enum class Kind { StopBefore, StopAfter, FailBefore, FailAfter }

    private var count = 0
    val hasHappened: Boolean get() = count > at

    suspend fun <T> step(failure: T, block: suspend () -> T): T {
        if (count++ != at) return block()
        if (kind == Kind.StopBefore) throw AppStopped()
        if (kind == Kind.FailBefore) return failure
        block()
        if (kind == Kind.StopAfter) throw AppStopped()
        return failure
    }

    companion object {
        val none get() = Interruption(at = -1, Kind.FailBefore)
    }
}
