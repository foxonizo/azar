// Optional Google Maven mirror. Some networks block dl.google.com (which serves
// AGP and all AndroidX artifacts). Set the mirror on the command line or in
// gradle.properties:
//
//   ./gradlew assembleDebug -PgoogleMavenMirror=https://maven.aliyun.com/repository/google
//
// Unset (the default), the build uses the standard repositories.
val googleMavenMirror: String? = providers.gradleProperty("googleMavenMirror").orNull

pluginManagement {
    val mirror = providers.gradleProperty("googleMavenMirror").orNull
    repositories {
        if (mirror != null) {
            maven(mirror) {
                content {
                    includeGroupByRegex("com\\.android.*")
                    includeGroupByRegex("com\\.google.*")
                    includeGroupByRegex("androidx.*")
                }
            }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (googleMavenMirror != null) {
            maven(googleMavenMirror)
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "TimeIr"

// `domain` is a pure Kotlin/JVM module (no Android) and always included, so its
// unit tests can run anywhere with a JDK + Maven Central.
include(":domain")

// `app` is the Android application. It needs the Android SDK and Google Maven
// (AGP + AndroidX). Skip it in environments without those:
//   ./gradlew -PskipAndroid=true :domain:test
val skipAndroid = providers.gradleProperty("skipAndroid").orNull?.toBoolean() ?: false
if (!skipAndroid) {
    include(":app")
}
