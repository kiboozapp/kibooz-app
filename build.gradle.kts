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
            // Alat bantu AGP membawa pustaka kecil yang punya perbaikan keamanan. Hapus tiap baris, dan cabang when yang sama di bawah, saat AGP memakai versi yang sama atau lebih baru.
            classpath("org.apache.commons:commons-lang3:3.18.0") // GHSA-j288-q9x7-2f5v
            classpath("org.apache.httpcomponents:httpclient:4.5.14") // GHSA-7r82-7xv7-xcpj
            classpath("org.bitbucket.b_c:jose4j:0.9.6") // GHSA-3677-xxcr-wjqv
            classpath("org.jdom:jdom2:2.0.6.1") // GHSA-2363-cqg2-863c
        }
    }
}

plugins {
    id("com.android.application") version "9.5.2" apply false
    // AGP 9 membawa dukungan Kotlin sendiri, jadi plugin org.jetbrains.kotlin.android tidak dipakai lagi
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlinx.kover") version "0.9.11" apply false
}

// Alat bantu AGP di proyek aplikasi juga memuat Bouncy Castle, Guava dan empat pustaka kecil di atas, di luar classpath skrip build, jadi versinya dipaksa di semua proyek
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
            when ("${requested.group}:${requested.name}") {
                "org.apache.commons:commons-lang3" -> {
                    useVersion("3.18.0")
                    because("GHSA-j288-q9x7-2f5v")
                }
                "org.apache.httpcomponents:httpclient" -> {
                    useVersion("4.5.14")
                    because("GHSA-7r82-7xv7-xcpj")
                }
                "org.bitbucket.b_c:jose4j" -> {
                    useVersion("0.9.6")
                    because("GHSA-3677-xxcr-wjqv")
                }
                "org.jdom:jdom2" -> {
                    useVersion("2.0.6.1")
                    because("GHSA-2363-cqg2-863c")
                }
            }
        }
    }
}
