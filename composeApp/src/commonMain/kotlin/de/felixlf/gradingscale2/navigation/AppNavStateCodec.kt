package de.felixlf.gradingscale2.navigation

import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json

/**
 * [AppNavState] as text. A saved state must never stop the app from starting: everything unreadable (broken text, a
 * route or tab that no longer exists, the text of a version with other fields) gives the start state.
 */
internal object AppNavStateCodec {
    /**
     * The routes come from the registered module, because iOS and web have no reflection. Array polymorphism, because a
     * route that is an enum cannot carry a JSON class discriminator.
     */
    private val json = Json {
        serializersModule = navSavedStateConfiguration.serializersModule
        useArrayPolymorphism = true
    }

    fun encode(state: AppNavState): String = json.encodeToString(AppNavState.serializer(), state)

    fun decode(text: String): AppNavState =
        Either.catch { json.decodeFromString(AppNavState.serializer(), text) }
            .map(::withOwnRoutesOnly)
            .getOrElse { AppNavState.Start }

    /** A route in the stack of another part could not be closed any more: [AppNavController] looks only in its own. */
    private fun withOwnRoutesOnly(state: AppNavState): AppNavState = RubricPart.entries.fold(state) { result, part ->
        result.withStack(part, result.stackOf(part).filter { partOf(it) == part }.toPersistentList())
    }
}
