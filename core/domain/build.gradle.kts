plugins {
    id("kmp-library-pure")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
    id(libs2.plugins.gmazzoBuildConfig.get().pluginId)
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".core.domain"
    }

    sourceSets {
        commonMain.dependencies {
            // Public: the sync row codecs take and return JsonElement.
            api(libs2.kotlinx.serialization)
        }
    }
}

buildConfig {
    className("BuildConfigs")
    val packageName = libs2.versions.applicationId.get()
    useKotlinOutput { internalVisibility = false }
    packageName(packageName)
    // Names the folders and keychain entries on the desktop. The production name must never change: the data lies there.
    buildConfigField("String", "DATA_NAME", "\"${buildEnvironment().nameOf(packageName)}\"")
    buildConfigField("Boolean", "IS_DEVELOPMENT", "${buildEnvironment() == BuildEnvironment.Development}")
    buildConfigField("String", "VERSION_CODE", "\"${libs2.versions.versionCode.get()}\"")
    buildConfigField("String", "VERSION_NAME", "\"${libs2.versions.versionName.get()}\"")
    buildConfigField("String", "ORGANIZATION", "\"${libs2.versions.organization.get()}\"")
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
        .orElse("de.felixlf.gradingscale2.entities.rubric.*")
    val targetTestsProp = providers.gradleProperty("pitest.targetTests")
        .orElse("de.felixlf.gradingscale2.entities.rubric.*Test")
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
            "--reportDir",
            reportDir.absolutePath,
            "--targetClasses",
            targetClassesProp.get(),
            "--targetTests",
            targetTestsProp.get(),
            "--excludedClasses",
            "*Test*,*$\$serializer",
            "--sourceDirs",
            sourceDirs.filter { it.exists() }.joinToString(",") { it.absolutePath },
            "--classPathFile",
            cpFile.absolutePath,
            "--avoidCallsTo",
            "kotlin.jvm.internal,org.slf4j,java.util.logging",
            "--outputFormats",
            "HTML,XML,CSV",
            "--timestampedReports=false",
            "--mutators",
            mutatorsProp.get(),
            "--threads",
            "4",
        )
    }
}
