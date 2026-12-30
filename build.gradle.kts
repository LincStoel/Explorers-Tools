plugins {
    id("java")
    id("net.neoforged.moddev") version "2.0.143"
}

group = "com.worldtraveler.explorerstools"
version = "1.4.2"

base {
    archivesName = "explorerstools"
}

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

repositories {
    mavenCentral()
}

// Ars Nouveau is optional at runtime - only compat.ars touches it, and only
// when the mod is loaded - so it is compiled against directly from the jar.
// Override with -ParsJar=<path>; see gradle.properties.
val arsJar = providers.gradleProperty("arsJar")
    .orElse("libs/ars_nouveau-1.21.1-5.13.1.jar")

// JEI is optional too: only JEI's own plugin discovery ever loads compat.jei, so its API is
// compileOnly. Override with -PjeiJar=<path>.
val jeiJar = providers.gradleProperty("jeiJar")
    .orElse("libs/jei-1.21.1-neoforge-19.51.0.418.jar")

// Sable (physics ships, used by Create Aeronautics) is optional: only compat.sable touches it, and
// only when it is loaded. Its API spans the Sable jar and the Sable Companion jar nested inside it
// (META-INF/jarjar). Override with -PsableJar=<path> / -PsableCompanionJar=<path>.
val sableJar = providers.gradleProperty("sableJar")
    .orElse("libs/sable-neoforge-1.21.1-2.0.6.jar")
val sableCompanionJar = providers.gradleProperty("sableCompanionJar")
    .orElse("libs/sable-companion-common-1.21.1-1.6.0.jar")

// RoadWeaver (roads between structures) is optional: only compat.roadweaver touches it, and only when
// it is loaded. Override with -ProadweaverJar=<path>.
val roadweaverJar = providers.gradleProperty("roadweaverJar")
    .orElse("libs/roadweaver-neoforge-2.3.1-1.21.1.jar")

// Via Romana (roads with fast travel) is optional: only compat.viaromana touches it, and only when it is
// loaded. Nexus and the Rosetta jars are nested inside its jar (META-INF/jarjar). Override with
// -PviaRomanaJar=<path> / -PnexusJar=<path> / -ProsettaJar=<path> / -ProsettaNetworkingJar=<path> /
// -ProsettaResourcesJar=<path>.
val viaRomanaJar = providers.gradleProperty("viaRomanaJar")
    .orElse("libs/via_romana-3.0.3+1.21.1-neoforge.jar")
val nexusJar = providers.gradleProperty("nexusJar")
    .orElse("libs/nexus-1.21.1-neoforge-0.1.0.jar")
val rosettaJar = providers.gradleProperty("rosettaJar")
    .orElse("libs/rosetta-1.21.1-neoforge-0.2.4.2.jar")
val rosettaNetworkingJar = providers.gradleProperty("rosettaNetworkingJar")
    .orElse("libs/rosetta-networking-1.21.1-neoforge-0.2.4.2.jar")
val rosettaResourcesJar = providers.gradleProperty("rosettaResourcesJar")
    .orElse("libs/rosetta-resources-1.21.1-neoforge-0.2.4.2.jar")

// The glider works with these when they are loaded, and only then touches them: it has a slot of its own in Accessories or
// Curios, and folds for a grappling hook (Grappling Hook Mod: Skybound) or a zipline (Ziplines Rezipped). Override with
// -PaccessoriesJar=<path> / -PcuriosJar=<path> / -PgrappleJar=<path> / -PziplineJar=<path>.
val accessoriesJar = providers.gradleProperty("accessoriesJar")
    .orElse("libs/accessories-neoforge-1.1.0-beta.54+1.21.1.jar")
val curiosJar = providers.gradleProperty("curiosJar")
    .orElse("libs/curios-neoforge-9.5.1+1.21.1.jar")
val grappleJar = providers.gradleProperty("grappleJar")
    .orElse("libs/grapplemod-1.1+1.21.1.neoforge.jar")
val ziplineJar = providers.gradleProperty("ziplineJar")
    .orElse("libs/zipline-1.5.3+1.21.1-neoforge.jar")

// Punchy! (first-person animations) draws hands of its own, which its API puts away while gliding. Only compat.punchy touches
// it, and only when it is loaded. Override with -PpunchyJar=<path>.
val punchyJar = providers.gradleProperty("punchyJar")
    .orElse("libs/punchy-3.2c-neoforge-1.21.1.jar")

// Punchy Moves (third-person animations) is told through its API to leave gliding players alone. Its licence forbids
// decompiling it: use only punchymoves.api. Override with -PpunchyMovesJar=<path>.
val punchyMovesJar = providers.gradleProperty("punchyMovesJar")
    .orElse("libs/punchy-moves-1.1-neoforge-1.21.1.jar")

// Dev-only test harness (see tools/testkit/README.md): a second mod that the
// test runs load alongside explorerstools. It is never part of the jar.
val testkit: SourceSet = sourceSets.create("testkit")

neoForge {
    version = "21.1.248"

    parchment {
        mappingsVersion = "2024.11.17"
        minecraftVersion = "1.21.1"
    }

    mods {
        create("explorerstools") {
            sourceSet(sourceSets.main.get())
        }
        create("explorerstools_testkit") {
            sourceSet(testkit)
        }
    }

    runs {
        create("client") {
            client()
            loadedMods = setOf(mods["explorerstools"])
        }
        create("server") {
            server()
            loadedMods = setOf(mods["explorerstools"])
        }
        create("testServer") {
            server()
            gameDirectory = layout.projectDirectory.dir("run-test/server")
            sourceSet = testkit
            loadedMods = setOf(mods["explorerstools"], mods["explorerstools_testkit"])
            programArgument("--nogui")
        }
        create("testClient") {
            client()
            gameDirectory = layout.projectDirectory.dir("run-test/client")
            sourceSet = testkit
            loadedMods = setOf(mods["explorerstools"], mods["explorerstools_testkit"])
            programArguments.addAll("--quickPlayMultiplayer", "127.0.0.1:25585", "--username", "TestBot",
                    "--width", "1280", "--height", "720")
        }
    }

    addModdingDependenciesTo(testkit)
}

dependencies {
    compileOnly(files(arsJar.get()))
    compileOnly(files(jeiJar.get()))
    compileOnly(files(sableJar.get(), sableCompanionJar.get()))
    compileOnly(files(roadweaverJar.get()))
    compileOnly(files(viaRomanaJar.get(), nexusJar.get(), rosettaJar.get(), rosettaNetworkingJar.get(),
            rosettaResourcesJar.get()))

    compileOnly(files(accessoriesJar.get(), curiosJar.get(), grappleJar.get(), ziplineJar.get()))
    compileOnly(files(punchyJar.get(), punchyMovesJar.get()))

    "testkitImplementation"(sourceSets.main.get().output)
    "testkitCompileOnly"(files(arsJar.get()))
    "testkitCompileOnly"(files(jeiJar.get(), grappleJar.get(), ziplineJar.get()))
    "testkitCompileOnly"(files(viaRomanaJar.get(), nexusJar.get()))

    // RoadWeaver ships an org.lwjgl.opencl module that needs org.lwjgl, which a dedicated server lacks.
    "testServerAdditionalRuntimeClasspath"("org.lwjgl:lwjgl:3.3.3")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The unit tests exercise pure logic that still uses Minecraft data carriers
// (BlockPos, ResourceLocation), so the test source set needs Minecraft on its
// classpath. ModDevGradle only wires that up for "main".
sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
}

tasks.test {
    useJUnitPlatform()
}

// neoforge.mods.toml takes the mod's version from ${file.jarVersion}, which
// reads Implementation-Version from the jar manifest. Without it the mods
// list shows "0.0NONE".
tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}
