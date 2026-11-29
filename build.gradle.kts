buildscript {
    dependencies {
        constraints {
            // Kover membawa FreeMarker 2.3.32 yang terkena GHSA-27j2-h3m2-8237. Hapus saat Kover sudah memakai versi yang diperbaiki.
            classpath("org.freemarker:freemarker:2.3.35")
            // AGP 9 membawa Bouncy Castle 1.80.2 yang terkena GHSA-9pwp-9qqc-pr26 dan GHSA-qp49-qgx5-5m26. Ketiga pustaka harus satu versi,
            // karena bcpkix 1.80.2 gagal memeriksa tanda tangan dengan bcprov yang lebih baru. Hapus saat AGP memakai versi 1.85 atau lebih baru.
            classpath("org.bouncycastle:bcprov-jdk18on:1.85")
            classpath("org.bouncycastle:bcpkix-jdk18on:1.85")
            classpath("org.bouncycastle:bcutil-jdk18on:1.85")
            // AGP 9 membawa Guava 33.4.0-jre yang terkena GHSA-xxph-c9ww-hj94. Hapus saat AGP memakai versi 33.7.2 atau lebih baru.
            classpath("com.google.guava:guava:33.7.2-jre")
        }
    }
}

plugins {
    id("com.android.application") version "9.5.2" apply false
    // AGP 9 membawa dukungan Kotlin sendiri, jadi plugin org.jetbrains.kotlin.android tidak dipakai lagi
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlinx.kover") version "0.9.11" apply false
}

// Alat bantu AGP di proyek aplikasi juga memuat Bouncy Castle dan Guava, di luar classpath skrip build di atas, jadi versinya dipaksa di semua proyek
allprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.bouncycastle" && requested.name in setOf("bcprov-jdk18on", "bcpkix-jdk18on", "bcutil-jdk18on")) {
                useVersion("1.85")
                because("GHSA-9pwp-9qqc-pr26 dan GHSA-qp49-qgx5-5m26")
            }
            if (requested.group == "com.google.guava" && requested.name == "guava") {
                useVersion("33.7.2-jre")
                because("GHSA-xxph-c9ww-hj94")
            }
        }
    }
}
