// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("com.android.application") version(libs.versions.agp) apply false
    id("com.android.library") version(libs.versions.agp) apply false
    id("org.jetbrains.kotlin.jvm") version(libs.versions.kotlin) apply false
    id("com.google.devtools.ksp") version(libs.versions.ksp) apply false
    id("org.jetbrains.kotlin.plugin.serialization") version(libs.versions.kotlin) apply false
    id("org.jetbrains.kotlin.plugin.compose") version(libs.versions.kotlin) apply false
}
