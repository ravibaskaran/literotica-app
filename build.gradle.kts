plugins {
    id("com.android.application") version "9.5.3" apply false
    // AGP 9.5 brings Kotlin Gradle plugin 2.2.10 at runtime, so the Compose
    // compiler plugin is pinned to the same version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
