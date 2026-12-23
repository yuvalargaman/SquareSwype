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
        // sherpa-onnx (on-device Hebrew speech recognition) is published as an AAR on JitPack only.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.k2-fsa") }
        }
    }
}

rootProject.name = "SquareSwype"
include(":app")
 