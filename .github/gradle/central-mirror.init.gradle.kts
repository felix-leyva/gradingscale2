// Maven Central rate-limits shared CI addresses (429), and Gradle gives up on a 429 instead of trying
// the next repository, so even a plugin that only the Plugin Portal has fails to resolve. Wherever
// the build declares Maven Central, CI reads Google's mirror of it. An artifact the mirror does not
// have yet is still found through the portal, which redirects to Central.
val mirrorUrl = "https://maven-central.storage-download.googleapis.com/maven2/"

fun RepositoryHandler.readCentralThroughMirror() {
    withType(MavenArtifactRepository::class.java).configureEach {
        if (url.toString().startsWith("https://repo.maven.apache.org/")) setUrl(mirrorUrl)
    }
}

beforeSettings {
    buildscript.repositories.readCentralThroughMirror()
    pluginManagement.repositories.readCentralThroughMirror()
    dependencyResolutionManagement.repositories.readCentralThroughMirror()
}

allprojects {
    buildscript.repositories.readCentralThroughMirror()
    repositories.readCentralThroughMirror()
}
