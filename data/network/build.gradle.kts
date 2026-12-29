@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import java.util.Properties

plugins {
    id("multiplatform-plugin")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
    id(libs2.plugins.gmazzoBuildConfig.get().pluginId)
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
            implementation(libs2.ktor.client.okhttp)
        }

        commonMain.dependencies {
            implementation(libs2.ktor.client.core)
            implementation(libs2.ktor.client.content.negotiation)
            implementation(libs2.ktor.serialization.kotlinx.json)
            implementation(libs2.ktor.client.logging)
            implementation(libs2.ktor.client.auth)
            implementation(libs2.kotlinx.collections.immutable)
            implementation(libs2.napier)
            implementation(projects.core.domain)
        }

        commonTest.dependencies {
            implementation(libs2.ktor.client.test)
            implementation(projects.tools.fakeSync)
        }

        jvmMain.dependencies {
            implementation(libs2.ktor.client.okhttp)
        }

        iosMain.dependencies {
            implementation(libs2.ktor.client.darwin)
        }

        val wasmJsMain by getting {
            dependencies {
                implementation(libs2.ktor.client.js)
            }
        }
    }
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".network"
    }
}

// Generate Firebase constants for the JVM build which does not has a plugin to generate the configuration
buildConfig {
    forClass("BuildBaseUrls") {
        packageName("de.felixlf.gradingscale2")

        // Read the property at configuration time, not task execution time
        // (plain Properties instead of AGP's internal gradleLocalProperties, removed in AGP 9)
        val localProperties = Properties().apply {
            val localPropertiesFile = rootDir.resolve("local.properties")
            if (localPropertiesFile.exists()) {
                localPropertiesFile.inputStream().use { load(it) }
            }
        }
        val baseUrl = providers.environmentVariable("GRADINGSCALE_BASE_URL").orNull?.takeIf { it.isNotBlank() }
            ?: localProperties.getProperty("GRADINGSCALE_BASE_URL")?.takeIf { it.isNotBlank() }
            ?: ""

        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")

        // Root of the database with the public shares (#115). Empty: the app offers no sharing.
        val sharedUrl = providers.environmentVariable("GRADINGSCALE_SHARED_URL").orNull?.takeIf { it.isNotBlank() }
            ?: localProperties.getProperty("GRADINGSCALE_SHARED_URL")?.takeIf { it.isNotBlank() }
            ?: ""

        buildConfigField("String", "SHARED_URL", "\"$sharedUrl\"")

        // Release switch for accounts, sync and sharing (#225). A Gradle property, not local.properties, and meant for the
        // command line: in a gradle.properties file it would reach the release builds of that machine too.
        val accountFeatures = providers.gradleProperty("gradingscale.accountFeatures").orNull.toBoolean()

        buildConfigField("Boolean", "ACCOUNT_FEATURES", "$accountFeatures")
    }
}

// The sync contract against the real rules runs only where the database emulator does (sync-transport.yml). jvmTest
// leaves those classes out, so that this task, which fails without an emulator, is the only way to run them.
val emulatorTests = "*EmulatorTest"

tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
    filter {
        excludeTestsMatching(emulatorTests)
        isFailOnNoMatchingTests = false
    }
}

tasks.register<Test>("rtdbEmulatorTest") {
    group = "verification"
    description = "Runs the sync transport contract against the Realtime Database emulator."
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
        .orElse("de.felixlf.gradingscale2.network.api.*")
    val targetTestsProp = providers.gradleProperty("pitest.targetTests")
        .orElse("de.felixlf.gradingscale2.network.api.*Test")
    val mutatorsProp = providers.gradleProperty("pitest.mutators")
        .orElse("STRONGER")
    val reportDirFile = layout.buildDirectory.dir("reports/pitest")
    val classpathFile = layout.buildDirectory.file("pitest/classpath.txt")

    doFirst {
        val cpFile = classpathFile.get().asFile
        cpFile.parentFile.mkdirs()
        cpFile.writeText(
            testClasspath.filter { it.exists() }.joinToString("\n") { it.absolutePath }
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
            "--threads", "4"
        )
    }
}

