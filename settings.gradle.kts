// SPDX-License-Identifier: GPL-2.0-or-later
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
