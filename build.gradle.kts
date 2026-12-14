// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Shared configuration lives in the modules; the root project only aggregates them.
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.jvm") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
}
