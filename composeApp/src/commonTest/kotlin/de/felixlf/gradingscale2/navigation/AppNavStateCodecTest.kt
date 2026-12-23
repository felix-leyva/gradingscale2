package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.modules.SerializersModuleCollector
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals

class AppNavStateCodecTest {
    private val deepState = AppNavState(
        tab = Destinations.GradeScaleCalculator,
        rubrics = persistentListOf(EditRubricRoute("r1")),
        classes = persistentListOf(ClassRoute("c1")),
    )

    private val deepText = """{"tab":"GradeScaleCalculator",""" +
        """"rubrics":[["de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute",{"rubricId":"r1"}]],""" +
        """"classes":[["de.felixlf.gradingscale2.feature.classes.api.ClassRoute",{"classId":"c1"}]]}"""

    private fun assertRoundTrip(state: AppNavState) = assertEquals(state, AppNavStateCodec.decode(AppNavStateCodec.encode(state)))

    @Test
    fun everyTabAndRoute_comesBackInOrder() = Destinations.entries.forEach { tab ->
        assertRoundTrip(AppNavState(tab, allRoutes.toPersistentList(), allRoutes.reversed().toPersistentList()))
        assertRoundTrip(AppNavState(tab, persistentListOf(), persistentListOf()))
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun allRoutes_areExactlyTheRegisteredOnes() {
        val registered = mutableSetOf<KClass<*>>()
        navSavedStateConfiguration.serializersModule.dumpTo(
            object : SerializersModuleCollector {
                override fun <Base : Any, Sub : Base> polymorphic(
                    baseClass: KClass<Base>,
                    actualClass: KClass<Sub>,
                    actualSerializer: KSerializer<Sub>,
                ) {
                    if (baseClass == NavKey::class) registered += actualClass
                }

                override fun <T : Any> contextual(kClass: KClass<T>, provider: (List<KSerializer<*>>) -> KSerializer<*>) = Unit

                override fun <Base : Any> polymorphicDefaultSerializer(
                    baseClass: KClass<Base>,
                    defaultSerializerProvider: (value: Base) -> SerializationStrategy<Base>?,
                ) = Unit

                override fun <Base : Any> polymorphicDefaultDeserializer(
                    baseClass: KClass<Base>,
                    defaultDeserializerProvider: (className: String?) -> DeserializationStrategy<Base>?,
                ) = Unit
            },
        )
        assertEquals(registered - Destinations::class, allRoutes.map { it::class }.toSet())
    }

    /** What is stored on the phones: a change here means that an update forgets the user's place. */
    @Test
    fun storedText_namesTabsAndRoutes() {
        assertEquals(deepText, AppNavStateCodec.encode(deepState))
        assertEquals(deepState, AppNavStateCodec.decode(deepText))
    }

    @Test
    fun unreadableText_givesTheStartState() {
        listOf(
            "",
            " ",
            "null",
            "[]",
            "{}",
            "3",
            "not json",
            deepText.dropLast(1),
            "$deepText}",
            deepText.replace("GradeScaleCalculator", "RemovedTab"),
            deepText.replace("\"GradeScaleCalculator\"", "1"),
            deepText.replace("EditRubricRoute", "RemovedRoute"),
            deepText.replace("\"rubricId\"", "\"otherField\""),
            deepText.replace("\"r1\"", "null"),
            deepText.replace("\"classes\"", "\"unknownList\""),
        ).forEach { text -> assertEquals(AppNavState.Start, AppNavStateCodec.decode(text), text) }
    }

    @Test
    fun saver_acceptsAnyStoredType() {
        assertEquals(deepState, AppNavControllerSaver.restore(deepText)?.state)
        listOf(3, true, listOf(Destinations.Rubrics.name), mapOf("tab" to "Rubrics"), "broken").forEach { stored ->
            assertEquals(AppNavState.Start, AppNavControllerSaver.restore(stored)?.state)
        }
    }
}
