// Firebase Auth 25 uses Kotlin 2.4 metadata. Pin a compatible compiler for AGP's built-in Kotlin.
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0") }
}
plugins { id("com.android.application") version "9.4.1" apply false
    id("com.google.android.libraries.mapsplatform.secrets-gradle-plugin") version "2.0.1" apply false
    id("com.google.gms.google-services") version "4.6.0" apply false}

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
