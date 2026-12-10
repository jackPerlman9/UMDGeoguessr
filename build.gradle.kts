// Firebase Auth 25 uses Kotlin 2.4 metadata. Pin a compatible compiler for AGP's built-in Kotlin.
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0") }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.maps.secrets) apply false
    alias(libs.plugins.google.services) apply false
}

// Keep generated resources and classes outside Documents. Numbered duplicate
// files have repeatedly appeared in the old app/build directory.
// The path suffix gives each checkout its own local build directory.
val localBuildRoot = gradle.gradleUserHomeDir.resolve(
    "project-builds/umd-geoguessr-${rootDir.absolutePath.hashCode().toUInt().toString(16)}"
)
allprojects {
    val moduleDirectory = if (path == ":") "root" else path.drop(1).replace(':', '/')
    layout.buildDirectory.set(localBuildRoot.resolve(moduleDirectory))

    val outputDirectory = layout.buildDirectory
    tasks.register("printBuildDirectory") {
        group = "help"
        description = "Print the local directory containing this module's generated build files."
        doLast { println(outputDirectory.get().asFile.absolutePath) }
    }
}
