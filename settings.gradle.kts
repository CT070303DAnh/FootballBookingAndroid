pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // JitPack — CHỈ cho MPAndroidChart (OWASP A03:2025 — chuỗi cung ứng).
        // Không giới hạn thì JitPack có thể trả lời cho mọi group com.github.*
        // (ví dụ com.github.bumptech.glide), mở đường cho thư viện bị tráo.
        maven {
            url = uri("https://jitpack.io")
            content { includeModule("com.github.PhilJay", "MPAndroidChart") }
        }
    }
}

rootProject.name = "AndroidAdvance"
include(":app")
 