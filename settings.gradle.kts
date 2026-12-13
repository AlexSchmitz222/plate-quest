// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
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
