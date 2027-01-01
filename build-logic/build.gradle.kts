plugins {
    `kotlin-dsl`
    `kotlin-dsl-precompiled-script-plugins`
}

dependencies {
    implementation(libs.gradle.agp)
    implementation(libs.gradle.jetbrainsCompose)
    implementation(libs.gradle.compose.compiler)
    implementation(libs.gradle.kotlinMultiplatform)
    implementation(libs.gradle.ksp)
    implementation(libs.gradle.google.services)
    implementation(libs.gradle.playPublisher)
    implementation(libs.gradle.kotlinxSerialization)
    implementation(libs.gradle.gmazzoBuildConfig)
    implementation(libs.gradle.aboutLibraries)
    implementation(libs.gradle.sonarqube)
    implementation(libs.gradle.firebase.crashlytics.buildtools)
    implementation(libs.gradle.sqldelight)
    implementation(libs.gson)
    implementation(libs.gradle.sentry)
    implementation(libs.gradle.sentryandroid)
    implementation(libs.gradle.koinCompiler)
    testImplementation(kotlin("test"))
}

tasks.test {
    // The cases that the scripts in firebase/review share, so that both rules cannot drift apart.
    val databaseAddresses = layout.projectDirectory.file("../firebase/database-addresses.json").asFile
    inputs.file(databaseAddresses).withPropertyName("databaseAddresses").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("gradingscale.databaseAddresses", databaseAddresses.path)
    // WebAccountProblemsTest must not take the unfilled template for a real one.
    inputs.file("../composeApp/src/jsMain/resources/firebase-config.js.template")
        .withPropertyName("firebaseConfigTemplate").withPathSensitivity(PathSensitivity.NONE)
}
