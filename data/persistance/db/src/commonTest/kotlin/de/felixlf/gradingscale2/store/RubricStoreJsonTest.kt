package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricStoreJsonTest {

    /**
     * Mirrors StorageConfig.defaultJson in :data:persistance:wasmjs-storage (web-only module, so not reachable from this
     * JVM-run commonTest). Keep the flags in sync: after a decode failure there the app starts empty (clearOnError).
     */
    private val storageJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** Mirrors rubricStorageConfig in wasmJsMain; RubricStoreCodecTest uses the real one but never runs. */
    private val rubricStoreJson = Json(storageJson) { allowSpecialFloatingPointValues = true }

    private val rubricJson = storageJson.encodeToString(Rubric.serializer(), LegacyClassesFixture.rubric)

    /** The pre-classes format as v1 wrote it: no schemaVersion/students/classes, groupName + students per evaluation. */
    private val legacyJson = """
        {"rubrics":[$rubricJson],
         "evaluations":[
          {"id":"e1","rubricId":"r1","name":"Ne1","groupName":"9b","students":[{"id":"s0","name":"anna"},{"id":"s1","name":"Anna"},{"id":"s2","name":"Ben"},{"id":"s3","name":"Anna"}]},
          {"id":"e2","rubricId":"r1","name":"Ne2","groupName":" 9B ","students":[{"id":"t1","name":"Anna"},{"id":"t2","name":"Cem"}]},
          {"id":"e3","rubricId":"r1","name":"Ne3","groupName":"","students":[{"id":"u1","name":"Anna"}]},
          {"id":"e4","rubricId":"r1","name":"Ne4","groupName":"","students":[{"id":"v1","name":"Anna"}]},
          {"id":"e5","rubricId":"r1","name":"Ne5","groupName":"Q","students":[]},
          {"id":"e6","rubricId":"r1","name":"Ne6","groupName":"9b","students":[{"id":"w1","name":"Anna"},{"id":"w2","name":"Anna"},{"id":"w3","name":"Anna"}]}
         ],
         "criterionGrades":[
          {"evaluationId":"e1","studentId":"s0","criterionId":"c1","levelKey":"e1s0c1","exactPercent":null},
          {"evaluationId":"e1","studentId":"s1","criterionId":"c1","levelKey":"e1s1c1","exactPercent":null},
          {"evaluationId":"e1","studentId":"s1","criterionId":"c2","levelKey":"e1s1c2","exactPercent":null},
          {"evaluationId":"e1","studentId":"s2","criterionId":"c1","levelKey":"e1s2c1","exactPercent":null},
          {"evaluationId":"e1","studentId":"s3","criterionId":"c1","levelKey":"e1s3c1","exactPercent":null},
          {"evaluationId":"e2","studentId":"t1","criterionId":"c1","levelKey":"e2t1c1","exactPercent":null},
          {"evaluationId":"e2","studentId":"t1","criterionId":"c2","levelKey":"e2t1c2","exactPercent":null},
          {"evaluationId":"e2","studentId":"t2","criterionId":"c1","levelKey":"e2t2c1","exactPercent":null},
          {"evaluationId":"e3","studentId":"u1","criterionId":"c1","levelKey":"e3u1c1","exactPercent":null},
          {"evaluationId":"e6","studentId":"w3","criterionId":"c1","levelKey":"e6w3c1","exactPercent":null}
         ]}
    """.trimIndent()

    @Test
    fun legacy_v1_json_decodes_and_migrates_without_wipe() {
        val decoded = storageJson.decodeFromString(RubricStoreData.serializer(), legacyJson)

        assertEquals(LegacyClassesFixture.legacyData, decoded)
        val migrated = RubricStoreMigration.migrate(decoded)
        assertEquals(LegacyClassesFixture.expectedClasses, migrated.classes)
        assertEquals(LegacyClassesFixture.expectedStudents, migrated.students)
        assertEquals(LegacyClassesFixture.expectedRosters, LegacyClassesFixture.rosterIds(migrated))
        assertEquals(LegacyClassesFixture.expectedGrades, migrated.criterionGrades.sortedWith(LegacyClassesFixture.gradeOrder))
    }

    @Test
    fun v2_round_trips_and_does_not_write_legacy_fields() {
        val migrated = RubricStoreMigration.migrate(LegacyClassesFixture.legacyData)

        val encoded = storageJson.encodeToString(RubricStoreData.serializer(), migrated)

        assertEquals(migrated, storageJson.decodeFromString(RubricStoreData.serializer(), encoded))
        val firstEvaluation = storageJson.parseToJsonElement(encoded).jsonObject.getValue("evaluations").jsonArray.first() as JsonObject
        assertFalse("groupName" in firstEvaluation)
        assertFalse("students" in firstEvaluation)
        assertTrue("classId" in firstEvaluation && "roster" in firstEvaluation)
        assertTrue("\"schemaVersion\":2" in encoded)
    }

    /** The field is new and has a default value, so rubrics saved by an older version are read as they are. */
    @Test
    fun rubric_without_levels_of_a_deleted_scale_is_read_and_with_them_round_trips() {
        val rubric = LegacyClassesFixture.rubric
        val olderJson = storageJson.parseToJsonElement(rubricJson).jsonObject.filterKeys { it != "deletedScaleLevels" }
        assertEquals(rubric, storageJson.decodeFromString(Rubric.serializer(), JsonObject(olderJson).toString()))

        val withLevels = rubric.copy(deletedScaleLevels = persistentListOf(CustomLevel("g1", "1", 0.88), CustomLevel("g2", "2", 0.0)))
        val encoded = storageJson.encodeToString(Rubric.serializer(), withLevels)
        assertEquals(withLevels, storageJson.decodeFromString(Rubric.serializer(), encoded))
    }

    /** A damaged grade must neither move the store to its backup key on load nor fail the next save. */
    @Test
    fun damaged_grades_decode_and_are_written_back_as_they_were() {
        val grades = listOf(1.5, -0.5, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN, 0.5)
            .mapIndexed { index, exact -> CriterionGrade("e1", "s1", "c$index", "g", exact) }
        val data = RubricStoreData(criterionGrades = grades.toPersistentList())

        val encoded = rubricStoreJson.encodeToString(RubricStoreData.serializer(), data)

        val decoded = rubricStoreJson.decodeFromString(RubricStoreData.serializer(), encoded)
        assertEquals(data, decoded)
        assertEquals(listOf(true, true, true, true, true, false), decoded.criterionGrades.map { it.isDamaged })
        val overflowing = encoded.replace("\"exactPercent\":1.5", "\"exactPercent\":1e999")
        val overflowed = rubricStoreJson.decodeFromString(RubricStoreData.serializer(), overflowing).criterionGrades.first()
        assertEquals(Double.POSITIVE_INFINITY, overflowed.exactPercent)
    }
}
