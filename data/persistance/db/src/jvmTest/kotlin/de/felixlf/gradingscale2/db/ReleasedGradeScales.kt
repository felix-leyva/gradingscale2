package de.felixlf.gradingscale2.db

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID

/**
 * The built-in scales as earlier versions stored them, before and after #97 gave them fixed ids, and as they are now: a new
 * install does not hold the same scales as an upgraded one since #391.
 */
internal object ReleasedGradeScales {
    /** From a frozen copy of the file those versions shipped. Ids are list positions, grade uuids look random. */
    val old: List<StoredScale> = scales(checkNotNull(javaClass.getResource("/released/grade_in_scale_v1.json")).readText())
        .mapIndexed { index, scale ->
            StoredScale(
                id = "$index",
                name = scale.text("gradeScaleName"),
                grades = scale.grades().mapIndexed { slot, grade ->
                    StoredGrade(oldUuid(index, slot), grade.text("namedGrade"), grade.percentage())
                },
            )
        }

    /** What the versions from #97 up to 2.0.1 installed, and what an upgrade makes of [old]: never the shipped file of today. */
    val withFixedIds: List<StoredScale> = old.map { scale ->
        val grades = scale.grades.mapIndexed { slot, grade -> grade.copy(uuid = "builtin-${scale.id}-$slot") }
        scale.copy(id = "builtin-${scale.id}", grades = grades)
    }

    /** What a new install gets now. */
    val shipped: List<StoredScale> = scalesOfCoreUi("grade_in_scale.json")

    /** What new installs do not get any more. */
    val retired: List<StoredScale> = scalesOfCoreUi("retired_grade_scales.json")

    /** From a file in `:core:ui`, which this module cannot depend on. */
    private fun scalesOfCoreUi(name: String): List<StoredScale> =
        scales(File("../../../core/ui/src/commonMain/composeResources/files/$name").readText()).map { scale ->
            StoredScale(
                id = scale.text("id"),
                name = scale.text("gradeScaleName"),
                grades = scale.grades().map { StoredGrade(it.text("id"), it.text("namedGrade"), it.percentage()) },
            )
        }

    fun oldUuid(scale: Int, slot: Int): String = UUID.nameUUIDFromBytes("$scale/$slot".toByteArray()).toString()

    private fun scales(text: String): List<JsonElement> = Json.parseToJsonElement(text).jsonArray

    private fun JsonElement.grades(): List<JsonElement> = jsonObject.getValue("grades").jsonArray

    private fun JsonElement.text(key: String): String = jsonObject.getValue(key).jsonPrimitive.content

    private fun JsonElement.percentage(): Double = jsonObject.getValue("percentage").jsonPrimitive.double
}
