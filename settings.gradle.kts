pluginManagement {
    repositories {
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
        google()
        mavenCentral()
    }
}

rootProject.name = "TimeIr"

// `domain` is a pure Kotlin/JVM module (no Android) and always included, so its
// unit tests can run anywhere with a JDK + Maven Central.
include(":domain")

// `app` is the Android application. It needs the Android SDK and Google Maven
// (AGP + AndroidX), which are unavailable in some sandboxed environments.
// Build/test it locally with the default settings; skip it with:
//   ./gradlew -PskipAndroid=true :domain:test
val skipAndroid = providers.gradleProperty("skipAndroid").orNull?.toBoolean() ?: false
if (!skipAndroid) {
    include(":app")
}
