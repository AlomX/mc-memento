plugins {
    id("dev.kikugie.stonecutter")
    id("net.neoforged.moddev") version "2.0.143" apply false
    id("net.fabricmc.fabric-loom") version "1.17.17" apply false // MC 26.x+ (unobfuscated)
}

stonecutter active "26.2-neoforge" /* [SC] DO NOT EDIT */

// Makes `//? fabric {` and `//? neoforge {` work in the shared sources.
stonecutter parameters {
    constants.match(current.project.substringAfterLast('-'), "fabric", "neoforge")
}

// ./gradlew buildAll  ->  every version, jars collected in build/dist
tasks.register<Copy>("buildAll") {
    group = "project"
    description = "Builds every version and collects the jars into build/dist"
    dependsOn(stonecutter.tasks.named("build"))
    from(fileTree("versions") { include("*/build/libs/*.jar"); exclude("**/*-sources.jar") })
    into(layout.buildDirectory.dir("dist"))
    eachFile { path = name }
    includeEmptyDirs = false
}
