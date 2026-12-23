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

rootProject.name = "RoshanKhata"
include(":app")
include(":shared")
// The Windows app (KMP Phase 6): the shared code and screens in a desktop window.
include(":desktop")
// A separate test app, built only by hand (.github/workflows/model-test.yml); without the switch this build does not know it.
if (providers.gradleProperty("modelTest").orNull == "true") include(":modeltest")
