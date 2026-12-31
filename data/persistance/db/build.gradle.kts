@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    id("multiplatform-plugin")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
    id(
        libs2.plugins.sqldelight
            .get()
            .pluginId,
    )
}

kotlin {

    wasmJs {
        browser {
            testTask {
                enabled = false
            }
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs2.android.driver)
        }

        nativeMain.dependencies {
            implementation(libs2.native.driver)
        }

        commonMain.dependencies {
            implementation(projects.core.domain)
            implementation(libs2.kotlinx.collections.immutable)
            implementation(libs2.coroutines.extensions)
            implementation(libs2.sqldelight.runtime)
            implementation(libs2.kotlinx.serialization)
            implementation(libs2.napier)
        }

        jvmMain.dependencies {
            implementation(libs2.sqlite.driver)
            implementation(libs2.appdirs)
        }

        jvmTest.dependencies {
            // The sync engine is tested here, against real SQL and triggers. Never a dependency of the module itself.
            implementation(projects.core.sync)
            implementation(projects.tools.fakeSync)
            // The sign-out as the app runs it, for SignOutTest.
            implementation(projects.core.usecases.api)
            implementation(projects.core.usecases.impl)
            // The real transport, for ConvergenceEmulatorTest only.
            implementation(projects.data.network)
        }

        val wasmJsMain by getting {
            dependencies {
                implementation(libs2.sqldelight.androidx.driver)
                implementation(libs2.sqldelight.androidx.driver.opfs)
                // Only for reading the data the app kept in localStorage before it used SQLite.
                implementation(project(":data:persistance:wasmjs-storage"))
            }
        }
    }
}

sqldelight {
    databases {
        create("Database") {
            packageName.set(libs.versions.applicationId)
            generateAsync.set(true)
        }
    }
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".db"
    }
}

// SqliteWasmVersionTest reads the Wasm yarn lock: CI builds no Wasm, so this is where a wrong SQLite version shows.
tasks.withType<Test>().configureEach {
    if (name == "jvmTest") {
        inputs.file(rootProject.file("kotlin-js-store/wasm/yarn.lock")).withPathSensitivity(PathSensitivity.RELATIVE)
        // A build with Wasm tasks writes that file: order after the writer without pulling it into a plain jvmTest.
        mustRunAfter(":kotlinWasmStoreYarnLock")
        // ReleasedGradeScales reads the shipped and the retired scales, which ShippedScalesHistoryTest compares with a frozen copy.
        listOf("grade_in_scale.json", "retired_grade_scales.json").forEach { name ->
            inputs.file(rootProject.file("core/ui/src/commonMain/composeResources/files/$name"))
                .withPathSensitivity(PathSensitivity.RELATIVE)
        }
    }
}

// Random work on several devices (#118) against the real rules needs the database emulator, so jvmTest leaves it out and a
// task of its own, which fails without an emulator, is the only way to run it.
val emulatorTests = "*EmulatorTest"

tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
    filter {
        excludeTestsMatching(emulatorTests)
        isFailOnNoMatchingTests = false
    }
}

tasks.register<Test>("convergenceEmulatorTest") {
    group = "verification"
    description = "Runs the convergence tests of the sync engine against the Realtime Database emulator."
    val testCompilation = kotlin.jvm().compilations.getByName("test")
    testClassesDirs = testCompilation.output.classesDirs
    classpath = files(testCompilation.output.allOutputs, testCompilation.runtimeDependencyFiles)
    filter { includeTestsMatching(emulatorTests) }
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
    systemProperty("rtdb.rules", rootProject.file("firebase/database.rules.json").absolutePath)
    val emulatorHost = providers.environmentVariable("FIREBASE_DATABASE_EMULATOR_HOST")
    doFirst {
        require(emulatorHost.isPresent) { "No database emulator: run this through `firebase emulators:exec`" }
    }
}

// Which seeds the convergence tests run: see AGENTS.md. They are test inputs, so another seed runs again.
tasks.withType<Test>().matching { it.name == "jvmTest" || it.name == "convergenceEmulatorTest" }.configureEach {
    listOf("convergence.seeds", "convergence.runs", "convergence.workerRuns").forEach { name ->
        providers.gradleProperty(name).orNull?.let { systemProperty(name, it) }
    }
}

val pitestConfiguration: Configuration = configurations.create("pitest")

dependencies {
    add("pitest", libs2.pitest.command.line)
}

val pitestJvm = tasks.register<JavaExec>("pitestJvm") {
    group = "verification"
    description = "Runs PITest mutation testing on JVM target."
    dependsOn("jvmTestClasses", "compileKotlinJvm")
    notCompatibleWithConfigurationCache("PITest dynamically reads test classpath and writes report")

    val testClasspath = files(tasks.named<Test>("jvmTest").map { it.classpath })
    val sourceDirs = listOf(
        file("src/commonMain/kotlin"),
        file("src/jvmMain/kotlin"),
    )

    classpath = pitestConfiguration
    mainClass.set("org.pitest.mutationtest.commandline.MutationCoverageReport")

    val targetClassesProp = providers.gradleProperty("pitest.targetClasses")
        .orElse("de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper*")
    val targetTestsProp = providers.gradleProperty("pitest.targetTests")
        .orElse("de.felixlf.gradingscale2.entities.daos.*Test")
    val mutatorsProp = providers.gradleProperty("pitest.mutators")
        .orElse("STRONGER")
    val reportDirFile = layout.buildDirectory.dir("reports/pitest")
    val classpathFile = layout.buildDirectory.file("pitest/classpath.txt")

    doFirst {
        val cpFile = classpathFile.get().asFile
        cpFile.parentFile.mkdirs()
        cpFile.writeText(
            testClasspath.filter { it.exists() }.joinToString("\n") { it.absolutePath },
        )

        val reportDir = reportDirFile.get().asFile
        reportDir.mkdirs()

        args(
            "--reportDir", reportDir.absolutePath,
            "--targetClasses", targetClassesProp.get(),
            "--targetTests", targetTestsProp.get(),
            "--excludedClasses", "*Test*",
            // They need the database emulator and would leave the suite red.
            "--excludedTestClasses", emulatorTests,
            "--sourceDirs", sourceDirs.filter { it.exists() }.joinToString(",") { it.absolutePath },
            "--classPathFile", cpFile.absolutePath,
            "--avoidCallsTo", "kotlin.jvm.internal,org.slf4j,java.util.logging",
            "--outputFormats", "HTML,XML,CSV",
            "--timestampedReports=false",
            "--mutators", mutatorsProp.get(),
            "--threads", "4",
        )
    }
}
