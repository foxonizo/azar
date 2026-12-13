// Root build file. Plugin versions are bound in gradle/libs.versions.toml and
// applied per-module via `alias(...)`.
//
// Only the pure-Kotlin/JVM plugins are declared here. The Android plugins are
// declared in app/build.gradle.kts so that a sandboxed environment without the
// Android SDK / Google Maven can still configure and build the pure-Kotlin
// `:domain` module alone (`./gradlew -PskipAndroid=true :domain:test`).
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
