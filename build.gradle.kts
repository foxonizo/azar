// Root build file. Plugin versions are bound in gradle/libs.versions.toml and
// applied per-module via `alias(...)`.
//
// No plugins are declared here on purpose: applying the Kotlin JVM plugin to the
// root project puts `kotlin-gradle-plugin` on the buildscript classpath, which
// then conflicts with `org.jetbrains.kotlin.android` requested by :app
// ("already on the classpath with an unknown version"). Each module declares the
// plugins it needs, so `:domain` can still be built alone with
// `./gradlew -PskipAndroid=true :domain:test`.
plugins {
}
