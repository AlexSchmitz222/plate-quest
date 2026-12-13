// SPDX-License-Identifier: CC-BY-NC-4.0
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "plate-quest"

include(":core")
include(":app")
