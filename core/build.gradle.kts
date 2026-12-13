// SPDX-License-Identifier: GPL-2.0-or-later
plugins {
    kotlin("jvm") version "2.5.0"
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
