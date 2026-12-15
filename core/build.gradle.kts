// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
plugins {
    kotlin("jvm")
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

// ./gradlew -q :core:dumpSounds writes the vehicle sounds to core/build/sounds (see tools/sounds.sh)
tasks.register<JavaExec>("dumpSounds") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.platequest.core.SoundDumpKt")
    args("build/sounds")
}

// ./gradlew -q :core:syncFrames -PsyncArgs="build/sync 35 0 1080x2400@2.75 sports" draws the rides for tools/sync.sh
tasks.register<JavaExec>("syncFrames") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.platequest.core.SyncVideoKt")
    jvmArgs("-Djava.awt.headless=true")
    args((project.findProperty("syncArgs") as String? ?: "build/sync 35 0 1080x2400@2.75").split(" "))
}
