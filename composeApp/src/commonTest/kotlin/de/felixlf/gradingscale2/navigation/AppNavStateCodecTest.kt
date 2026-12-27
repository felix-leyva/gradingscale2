package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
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
        part = RubricPart.Classes,
        evaluations = persistentListOf(EvaluationRoute("e1"), GradeStudentRoute("e1", "s1")),
        rubrics = persistentListOf(EditRubricRoute("r1")),
        classes = persistentListOf(ClassRoute("c1")),
        importPlace = ImportPlace(ImportPart.Rubrics, "DE"),
    )

    private val evaluationsText = """"evaluations":[""" +
        """["de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute",{"evaluationId":"e1"}],""" +
        """["de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute",{"evaluationId":"e1","studentId":"s1"}]],"""

    private val deepText = """{"tab":"GradeScaleCalculator","part":"Classes",""" +
        evaluationsText +
        """"rubrics":[["de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute",{"rubricId":"r1"}]],""" +
        """"classes":[["de.felixlf.gradingscale2.feature.classes.api.ClassRoute",{"classId":"c1"}]],""" +
        """"importPlace":{"part":"Rubrics","country":"DE"}}"""

    private fun assertRoundTrip(state: AppNavState) = assertEquals(state, AppNavStateCodec.decode(AppNavStateCodec.encode(state)))

    @Test
    fun everyTabPartAndRoute_comesBackInOrder() = Destinations.entries.forEach { tab ->
        RubricPart.entries.forEach { part ->
            val place = AppNavState.Start.copy(tab = tab, part = part)
            assertRoundTrip(place)
            listOf(allRoutes, allRoutes.reversed()).forEach { routes ->
                assertRoundTrip(
                    RubricPart.entries.fold(place) { state, owner ->
                        state.withStack(owner, routes.filter { partOf(it) == owner }.toPersistentList())
                    },
                )
            }
        }
    }

    /** Nothing in the app writes this; without the rule such a screen could not be closed by its arrow. */
    @Test
    fun routeInAWrongStack_isDropped_andTheRestStays() {
        val everywhere = allRoutes + RubricPart.entries + Destinations.entries
        val mixed = deepState.copy(
            evaluations = everywhere.toPersistentList(),
            rubrics = (everywhere.reversed()).toPersistentList(),
            classes = persistentListOf(EditRubricRoute("r2")),
        )
        val expected = deepState.copy(
            evaluations = persistentListOf(EvaluationRoute("e1"), GradeStudentRoute("e1", "s1")),
            rubrics = persistentListOf(EditRubricRoute("r1"), CreateRubricRoute),
            classes = persistentListOf(),
        )
        assertEquals(expected, AppNavStateCodec.decode(AppNavStateCodec.encode(mixed)))
    }

    /** What parts 3 to 8 of #68 stored. All of it starts over, evenly: the tabs Rubrics and Classes are gone. */
    @Test
    fun textOfAnOlderVersion_givesTheStartState() {
        val editor = """["de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute",{"rubricId":"r1"}]"""
        val list = """["de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute",{"rubricId":"r1"}]"""
        val schoolClass = """["de.felixlf.gradingscale2.feature.classes.api.ClassRoute",{"classId":"c1"}]"""
        listOf(
            """{"tab":"Rubrics","rubrics":[],"classes":[]}""",
            """{"tab":"Rubrics","rubrics":[$editor,$list],"classes":[]}""",
            """{"tab":"Classes","rubrics":[],"classes":[$schoolClass]}""",
            """{"tab":"GradeScaleCalculator","rubrics":[$editor],"classes":[$schoolClass]}""",
            """{"tab":"GradeImporter","rubrics":[],"classes":[]}""",
        ).forEach { text -> assertEquals(AppNavState.Start, AppNavStateCodec.decode(text), text) }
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
        assertEquals(registered - Destinations::class - RubricPart::class, allRoutes.map { it::class }.toSet())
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
            deepText.replace("\"part\":\"Classes\",", ""),
            deepText.replace("\"part\":\"Classes\"", "\"part\":\"RemovedPart\""),
            deepText.replace(evaluationsText, ""),
        ).forEach { text -> assertEquals(AppNavState.Start, AppNavStateCodec.decode(text), text) }
    }

    @Test
    fun saver_acceptsAnyStoredType() {
        assertEquals(deepState, AppNavControllerSaver.restore(deepText)?.state)
        listOf(3, true, listOf("Rubrics"), mapOf("tab" to "Rubrics"), "broken").forEach { stored ->
            assertEquals(AppNavState.Start, AppNavControllerSaver.restore(stored)?.state)
        }
    }
}
