buildscript {
    dependencies {
        constraints {
            // Kover membawa FreeMarker 2.3.32 yang terkena GHSA-27j2-h3m2-8237. Hapus saat Kover sudah memakai versi yang diperbaiki.
            classpath("org.freemarker:freemarker:2.3.35")
        }
    }
}

plugins {
    id("com.android.application") version "9.5.2" apply false
    // AGP 9 membawa dukungan Kotlin sendiri, jadi plugin org.jetbrains.kotlin.android tidak dipakai lagi
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlinx.kover") version "0.9.11" apply false
}
