pluginManagement {
    repositories {
        exclusiveContent {
            forRepository {
                maven {
                    url = uri(providers.gradleProperty("fuyaoRepository").orNull
                        ?: rootDir.resolve("../../FuyaoUI/build/repository"))
                }
            }
            filter {
                includeModule("ing.fuyaoskyrocket.ui.apk", "ing.fuyaoskyrocket.ui.apk.gradle.plugin")
                includeModule("ing.fuyaoskyrocket.ui", "fuyao-apk")
            }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository {
                maven {
                    url = uri(providers.gradleProperty("fuyaoRepository").orNull
                        ?: rootDir.resolve("../../FuyaoUI/build/repository"))
                }
            }
            filter { includeGroup("ing.fuyaoskyrocket.ui") }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "FuyaoPhotos"
include(":app")
