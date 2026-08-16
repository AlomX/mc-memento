pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.9.7"
}

stonecutter {
    create(rootProject) {
        fun mc(version: String, vararg loaders: String) = loaders.forEach {
            val script = if (it == "fabric" && !version.startsWith("1.")) "fabric-26plus" else it
            version("$version-$it", version).buildscript = "build.$script.gradle.kts"
        }

        // ModJam 2026 requires MC 26.1+.
        if (JavaVersion.current() >= JavaVersion.VERSION_25) {
            // Add "fabric" to either line to light up the Fabric targets; the buildscript and
            // fabric.mod.json are already here, only MementoRegistry needs a //? fabric { } branch.
            mc("26.1.2", "neoforge")
            mc("26.2", "neoforge")
        } else error("Memento needs Gradle on Java 25+, got ${JavaVersion.current()}")

        vcsVersion = "26.2-neoforge"
    }
}

rootProject.name = "memento"
