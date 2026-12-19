plugins {
    kotlin("jvm")
    id(libs2.plugins.jetbrainsCompose.get().pluginId)
    id(libs2.plugins.compose.compiler.get().pluginId)
}

kotlin {
    jvmToolchain(libs2.versions.java.get().toInt())
}

dependencies {
    implementation(compose.runtime)
    implementation(compose.ui)
    implementation(compose.desktop.currentOs)
    testImplementation(libs2.kotlin.test)
}
