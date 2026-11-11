plugins {
    id("java")
    id("net.neoforged.moddev") version "2.0.143"
}

group = "com.worldtraveler.explorerstools"
version = "1.1.0"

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

    "testkitImplementation"(sourceSets.main.get().output)
    "testkitCompileOnly"(files(arsJar.get()))
    "testkitCompileOnly"(files(jeiJar.get()))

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
