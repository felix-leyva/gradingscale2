package de.felixlf.gradingscale2.sync.setup

/**
 * The units of the account that no unit here has the key of. Each is paired with at most one unit here (rules 10 and 11),
 * so two copies that one side made on purpose stay two.
 */
internal class Unpaired<T : Any>(candidates: List<T>) {
    private val free = candidates.toMutableList()

    fun take(choose: (List<T>) -> T?): T? = choose(free)?.also { free.remove(it) }
}
