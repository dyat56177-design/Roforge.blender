pluginManagement {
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
rootProject.name = "roboforge-3d"
include(":app")
include(":core:math", ":core:json", ":core:project")
include(":engine:mesh", ":engine:scene", ":engine:editor")
