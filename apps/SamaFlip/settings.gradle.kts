// SuperAwesomeMagicalMobile: the flip-phone companion apps (D85). Apache-2.0.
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
rootProject.name = "SamaFlip"
include(":ui", ":link", ":home", ":store", ":wifi", ":house", ":health", ":photos")
