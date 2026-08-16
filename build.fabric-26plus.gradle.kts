// Fabric for MC 26.x+: the game ships unobfuscated, so there are no mappings,
// no remapJar, and mod deps come in as plain `implementation`.
// (1.21.x and older use build.fabric.gradle.kts, which is the mappings-era setup.)
plugins {
    id("net.fabricmc.fabric-loom")
}

val mc = stonecutter.current.version
val loader = "fabric"
val modId = prop("mod.id")

group = prop("mod.group")
base.archivesName = modId
// -> build/libs/examplemod-1.0.0+fabric-26.1.2.jar
version = "${prop("mod.version")}+$loader-$mc"

java.toolchain.languageVersion = JavaLanguageVersion.of(prop("java.version").toInt())
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    implementation("net.fabricmc:fabric-loader:${prop("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${prop("deps.fabric_api")}")
}

loom {
    mods { register(modId) { sourceSet(sourceSets["main"]) } }
}

// Per-version resource overrides live in versions/<id>/src/main/resources.
sourceSets["main"].resources.srcDir(file("src/main/resources"))

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    val props = mapOf(
        "id" to modId,
        "name" to prop("mod.name"),
        "version" to prop("mod.version"),
        "group" to prop("mod.group"),
        "description" to prop("mod.description"),
        "author" to prop("mod.author"),
        "license" to prop("mod.license"),
        "minecraft" to mc,
        "pack_format" to prop("pack.format"),
        "java" to prop("java.version"),
        "fabric_loader" to prop("deps.fabric_loader"),
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "pack.mcmeta")) { expand(props) }
    exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml")
}

fun prop(key: String): String = project.property(key).toString()
