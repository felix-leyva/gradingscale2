package de.felixlf.gradingscale2.webmigration

/**
 * The stored documents as the released web app wrote them: literal output of the serializers it used (line breaks added),
 * so that a later model change that stops reading old data fails a test. Do not regenerate them from today's models.
 * Ids are deliberately not in alphabetical order.
 */
internal object LegacyWebFixtures {
    val gradeScales = """
        {"gradeScales":[{"id":"9","gradeScaleName":"Nine","totalPoints":20.0,
        "grades":[{"namedGrade":"B","percentage":0.5,"idOfGradeScale":"9","nameOfScale":"Nine","uuid":"g-z"},
        {"namedGrade":"A","percentage":0.9,"idOfGradeScale":"9","nameOfScale":"Nine","uuid":"g-a"}]},
        {"id":"0","gradeScaleName":"Zero","totalPoints":10.0,
        "grades":[]},
        {"id":"3","gradeScaleName":"Three","totalPoints":15.0,
        "grades":[{"namedGrade":"1","percentage":0.88,"idOfGradeScale":"3","nameOfScale":"Three","uuid":"g-m"}]}]}
    """.trimIndent()

    val weightedGrades = """
        {"weightedGrades":[{"percentage":0.8,"weight":2.0,"uuid":"w-z"},
        {"percentage":0.25,"weight":1.0,"uuid":"w-a"},
        {"percentage":1.0,"weight":0.0,"uuid":"w-m"}]}
    """.trimIndent()

    val rubrics = """
        {"schemaVersion":2,
        "rubrics":[{"id":"r-z","name":"Oral","subject":"Spanish","gradeScaleId":"9","levelMode":{"type":"de.felixlf.gradingscale2.entities.models.rubric.LevelMode.Custom","levels":[{"id":"lv-z","name":"Good","startPercent":0.6},
        {"id":"lv-a","name":"Basic","startPercent":0.0}]},
        "criteria":[{"id":"c-z","name":"Content","weight":0.6,"subCriteria":[{"id":"c-z2","name":"Facts","weight":0.75,"subCriteria":[]},
        {"id":"c-z1","name":"Order","weight":0.25,"subCriteria":[]}]},
        {"id":"c-a","name":"Style","weight":0.4,"subCriteria":[]}],
        "descriptors":[{"rubricId":"r-z","criterionId":"c-a","levelKey":"lv-a","text":"Plain"},
        {"rubricId":"r-z","criterionId":"c-z2","levelKey":"lv-z","text":"All facts right"}],"isDraft":false,"deletedScaleLevels":[]},
        {"id":"r-a","name":"Talk","subject":null,"gradeScaleId":"gone","levelMode":{"type":"de.felixlf.gradingscale2.entities.models.rubric.LevelMode.OnePerGrade"},
        "criteria":[{"id":"c-only","name":"Delivery","weight":1.0,"subCriteria":[]}],
        "descriptors":[],"isDraft":true,"deletedScaleLevels":[{"id":"g-gone2","name":"2","startPercent":0.5},
        {"id":"g-gone1","name":"6","startPercent":0.0}]}],
        "evaluations":[{"id":"e-z","rubricId":"r-z","name":"Term 2","classId":"k-z",
        "roster":[{"studentId":"s-z","leftClass":false},
        {"studentId":"s-m","leftClass":true},
        {"studentId":"s-a","leftClass":false}]},
        {"id":"e-a","rubricId":"r-a","name":"Term 1","classId":"k-z",
        "roster":[{"studentId":"s-a","leftClass":false},
        {"studentId":"s-z","leftClass":false}]}],
        "criterionGrades":[{"evaluationId":"e-z","studentId":"s-z","criterionId":"c-z2","levelKey":"lv-z","exactPercent":null},
        {"evaluationId":"e-z","studentId":"s-m","criterionId":"c-a","levelKey":"lv-a","exactPercent":0.0},
        {"evaluationId":"e-z","studentId":"s-a","criterionId":"c-a","levelKey":"lv-z","exactPercent":1.0},
        {"evaluationId":"e-a","studentId":"s-a","criterionId":"c-only","levelKey":"g-gone2","exactPercent":0.5}],
        "students":[{"id":"s-z","name":"Zoe"},
        {"id":"s-a","name":"Ana"},
        {"id":"s-m","name":"Mia"}],
        "classes":[{"id":"k-z","name":"9b","archived":false,"studentIds":["s-a","s-z"]},
        {"id":"k-a","name":"Old","archived":true,"studentIds":["s-m"]}]}
    """.trimIndent()

    /** Damaged items are written back last in their list, non-finite numbers as strings (#99). */
    val damagedGradeScales = """
        {"gradeScales":[{"id":"5","gradeScaleName":"Fine","totalPoints":5.0,
        "grades":[]},
        {"id":"1","gradeScaleName":"Broken","totalPoints":0.0,
        "grades":[]},
        {"id":"2","gradeScaleName":"NaN scale","totalPoints":"NaN",
        "grades":[]}]}
    """.trimIndent()

    val damagedRubrics = """
        {"schemaVersion":2,
        "rubrics":[{"id":"r-fine","name":"Fine","subject":null,"gradeScaleId":"9","levelMode":{"type":"de.felixlf.gradingscale2.entities.models.rubric.LevelMode.OnePerGrade"},
        "criteria":[{"id":"c-fine","name":"C","weight":1.0,"subCriteria":[]}],
        "descriptors":[],"isDraft":false,"deletedScaleLevels":[]},
        {"id":"r-nan","name":"NaN weights","gradeScaleId":"9",
        "criteria":[{"id":"c-nan","name":"C","weight":"NaN"}]}],
        "evaluations":[],
        "criterionGrades":[],
        "students":[],
        "classes":[]}
    """.trimIndent()

    val released = LegacyWebText(gradeScales = gradeScales, weightedGrades = weightedGrades, rubrics = rubrics)

    /**
     * Before classes existed: no students or classes, the group name and the students on each evaluation. The data of
     * LegacyClassesFixture, plus one grade whose student is on no roster.
     */
    val preClassesRubrics = """
        {"rubrics":[{"id":"r1","name":"Oral exam","subject":null,"gradeScaleId":"de","levelMode":{"type":"de.felixlf.gradingscale2.entities.models.rubric.LevelMode.OnePerGrade"},"criteria":[{"id":"c1","name":"One","weight":0.5,"subCriteria":[]},{"id":"c2","name":"Two","weight":0.5,"subCriteria":[]}],"descriptors":[],"isDraft":false}],
         "evaluations":[
          {"id":"e1","rubricId":"r1","name":"Ne1","groupName":"9b","students":[{"id":"s0","name":"anna"},{"id":"s1","name":"Anna"},{"id":"s2","name":"Ben"},{"id":"s3","name":"Anna"}]},
          {"id":"e2","rubricId":"r1","name":"Ne2","groupName":" 9B ","students":[{"id":"t1","name":"Anna"},{"id":"t2","name":"Cem"}]},
          {"id":"e3","rubricId":"r1","name":"Ne3","groupName":"","students":[{"id":"u1","name":"Anna"}]},
          {"id":"e4","rubricId":"r1","name":"Ne4","groupName":"","students":[{"id":"v1","name":"Anna"}]},
          {"id":"e5","rubricId":"r1","name":"Ne5","groupName":"Q","students":[]},
          {"id":"e6","rubricId":"r1","name":"Ne6","groupName":"9b","students":[{"id":"w1","name":"Anna"},{"id":"w2","name":"Anna"},{"id":"w3","name":"Anna"}]}
         ],
         "criterionGrades":[
          {"evaluationId":"e1","studentId":"gone","criterionId":"c1","levelKey":"lost","exactPercent":null},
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
}
