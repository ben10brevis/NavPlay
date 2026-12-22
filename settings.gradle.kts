rootProject.name = "NavPlay"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        maven("https://jitpack.io")
    }
}

val includeNavTune = providers.gradleProperty("navplay.includeNavTune")
    .map(String::toBooleanStrict)
    .getOrElse(true)

include(":composeApp")
include(":androidApp")
include(":baselineprofile")
if (includeNavTune) {
    include(":bitchord:shared")
    include(":bitchord:sharedUi")
    include(":bitchord:app")
}
