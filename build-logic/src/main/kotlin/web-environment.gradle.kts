import org.gradle.language.jvm.tasks.ProcessResources

// The files of the web build that depend on the environment (#374).
val webEnvironment = buildEnvironment()

val writeWebEnvironment = tasks.register<WriteEnvironmentTask>("writeWebEnvironment") {
    environment.set(webEnvironment.gradleName)
    folder.set(layout.buildDirectory.dir("generated/webEnvironment"))
}

tasks.withType<ProcessResources>().matching { it.name == "wasmJsProcessResources" }.configureEach {
    if (webEnvironment == BuildEnvironment.Development) {
        // The one in the source folder is the production file.
        val sources = projectDir.resolve("src")
        exclude { it.name == "firebase-config.js" && it.file.startsWith(sources) }
        val developmentConfig = developmentFile("firebase-config.js")
        from(developmentConfig)
        doFirst {
            require(!developmentConfig.isFile || "databaseURL" !in developmentConfig.readText()) {
                "The development firebase-config.js must not name a databaseURL"
            }
        }
    }
    from(writeWebEnvironment)
}
