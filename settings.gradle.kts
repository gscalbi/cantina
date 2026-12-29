rootProject.name = "cantina"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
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

include(":androidApp")
include(":composeApp")
include(":core:domain")
include(":core:data")
include(":core:presentation")
include(":core:designsystem")
include(":feature:auth:domain")
include(":feature:auth:data")
include(":feature:auth:presentation")
include(":feature:games:data")
include(":feature:games:domain")
include(":feature:games:data")
include(":feature:games:presentation")
include(":feature:kitchen:domain")
include(":feature:kitchen:data")
include(":feature:kitchen:presentation")
include(":feature:menu:domain")
include(":feature:menu:data")
include(":feature:menu:presentation")
include(":feature:menuedit:domain")
include(":feature:menuedit:data")
include(":feature:menuedit:presentation")
include(":server")
