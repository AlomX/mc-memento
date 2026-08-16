plugins {
    id("net.neoforged.moddev")
}

val mc = stonecutter.current.version
val loader = "neoforge"
val modId = prop("mod.id")

group = prop("mod.group")
base.archivesName = modId
// -> build/libs/examplemod-1.0.0+neoforge-1.21.1.jar
version = "${prop("mod.version")}+$loader-$mc"

java.toolchain.languageVersion = JavaLanguageVersion.of(prop("java.version").toInt())
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

neoForge {
    version = prop("deps.neoforge")

    runs {
        register("client") {
            client()
            gameDirectory = file("run")
            ideName = "NeoForge Client $mc"
            // -Pmcuser=Name to film as somebody else. Memento colours each carrier by their UUID,
            // and the dev UUID is derived from the name, so two names really do read as two hands.
            programArgument("--username=${project.findProperty("mcuser") ?: "Dev"}")
        }
        register("server") {
            server()
            gameDirectory = file("run")
            ideName = "NeoForge Server $mc"
        }
    }

    mods {
        register(modId) { sourceSet(sourceSets["main"]) }
    }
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
        "pack_format_min" to prop("pack.format.min"),
        "pack_format_max" to prop("pack.format.max"),
        "java" to prop("java.version"),
        "neoforge_major" to prop("deps.neoforge").substringBefore('.'),
    )
    inputs.properties(props)
    filesMatching(listOf("META-INF/neoforge.mods.toml", "pack.mcmeta")) { expand(props) }
    exclude("fabric.mod.json", "META-INF/mods.toml")
}

// Stonecutter must preprocess the shared sources before MDG reads them.
tasks.named("createMinecraftArtifacts") { dependsOn(tasks.named("stonecutterGenerate")) }

fun prop(key: String): String = project.property(key).toString()
