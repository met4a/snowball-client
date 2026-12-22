plugins {
    // Applies the Loom variant each Minecraft version needs (see settings.gradle.kts).
    id("dev.kikugie.loom-back-compat")
}

// Read once at project level; inside task blocks property() would look on the task instead.
val modVersion = project.property("mod.version").toString()
val minecraftRange = project.property("mod.mc_compat").toString()
val minecraftVersion = sc.current.version

version = "$modVersion+${sc.current.version}"
base.archivesName = "snowball-client"

val requiredJava: JavaVersion = if (sc.current.parsed >= "26.1") JavaVersion.VERSION_25 else JavaVersion.VERSION_21

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    // Mojang mappings on obfuscated versions (1.21.x); 26.x ships with readable names.
    loomx.applyMojangMappings()
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // Compatibility runs with the optimisation mods the launcher installs (Sodium, ImmediatelyFast,
    // Iris...): dev runs only, never in the jar. One folder of jars per Minecraft version, since each
    // version needs its own builds: ./gradlew :26.2:runClientGameTest -PcompatMods.26.2=<folder of jars>
    project.findProperty("compatMods.$minecraftVersion")?.toString()?.let { dir ->
        val config = if (configurations.findByName("modLocalRuntime") != null) "modLocalRuntime" else "localRuntime"
        add(config, fileTree(dir) { include("*.jar") })
    }
}

loom {
    runConfigs.all {
        // Keep the dev run directory out of the source tree and shared between versions.
        runDirectory = rootProject.file("run")
    }
}

fabricApi {
    // Real in-game UI tests: `./gradlew :26.2:runClientGameTest` drives the menu and takes screenshots.
    configureTests {
        createSourceSet = true
        modId = "snowballclient-gametest"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
    }
}

java {
    withSourcesJar()
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    toolchain {
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    withType<JavaCompile>().configureEach {
        options.release = requiredJava.majorVersion.toInt()
        options.encoding = "UTF-8"
        // Show every error when porting to another version, not just the first hundred.
        options.compilerArgs.addAll(listOf("-Xmaxerrs", "5000"))
    }

    processResources {
        val props = mapOf(
            "version" to modVersion,
            "minecraft" to minecraftRange,
            "java" to requiredJava.majorVersion,
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") { expand(props) }
        filesMatching("snowballclient*.mixins.json") { expand(props) }
    }

    test {
        useJUnitPlatform()
        testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }

    withType<Jar>().configureEach {
        from(rootProject.file("../LICENSE")) { rename { "${it}_snowball-client" } }
    }

    // Collects every version's jar into build/libs/launcher/, the folder the launcher bundles and reads in development.
    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds this version's jar and copies it to build/libs/launcher/"
        from(loomx.modJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/launcher"))
    }

    // Website screenshots in real worlds: ./gradlew :26.2:runClientGameTest -Pscene
    matching { it.name == "runClientGameTest" }.configureEach {
        if (project.hasProperty("scene")) (this as JavaExec).systemProperty("snowball.scene", "true")
        // Lists flashing frames without failing, while tracking one down: -PflickerReport
        if (project.hasProperty("flickerReport")) (this as JavaExec).systemProperty("snowball.flicker.report", "true")
        // Runs only some of the tests, by name: -Ponly=menu,flicker,render
        if (project.hasProperty("only")) (this as JavaExec).systemProperty("snowball.only", project.property("only").toString())
        // Another graphics backend (26.2 can run on Vulkan): -Pbackend=vulkan. Always named on 26.2, where Snowball starts on Vulkan by default.
        val backend = project.findProperty("backend")?.toString() ?: "opengl"
        if (sc.current.parsed >= "26.2") (this as JavaExec).args("--graphicsBackend", backend)
        // Compatibility runs: an Iris shader pack the Snowglass test turns on (Iris must be in -PcompatMods.<version>)
        project.findProperty("compatShaderpack")?.let { (this as JavaExec).systemProperty("snowball.compat.shaderpack", it.toString()) }
        // Pretends the glass shaders failed, to check menus fall back to solid panels: -PglassFail
        val glassFail = project.hasProperty("glassFail")
        if (glassFail) (this as JavaExec).systemProperty("snowball.glass.failForTest", "true")
        // Snowglass screenshots are copied next to the design docs, per Minecraft version and graphics backend.
        val shots = if (glassFail) "$backend-fallback" else backend
        (this as JavaExec).systemProperty("snowball.screenshots", rootProject.file("../docs/ui-revamp/screenshots/$minecraftVersion/$shots").absolutePath)
        // Screens changed by the 3.0 work (docs/v3) are photographed next to its plan.
        (this as JavaExec).systemProperty("snowball.v3screenshots", rootProject.file("../docs/v3/screenshots/$minecraftVersion").absolutePath)
    }
}

// The FPS benchmark (docs/perf/README.md): a development-only mod in its own source set, never in the
// jar players get (buildAndCollect copies only the main jar). It runs in its own folder,
// run-bench/<Minecraft version>/, so its world and options never mix with the game tests', or with
// another version's: a world saved by 26.2 cannot be opened by 1.21.11.
//   ./gradlew :26.2:runClientBench -Pbench=<name> [-PbenchSetup=glass=full,sky=off] [-PbenchWarmup=60] [-PbenchCapture=120]
val benchSourceSet: SourceSet = sourceSets.create("bench") {
    compileClasspath += sourceSets["main"].compileClasspath + sourceSets["main"].output
    runtimeClasspath += sourceSets["main"].runtimeClasspath + sourceSets["main"].output
}

loom {
    mods.maybeCreate("snowballclient-bench").sourceSet(benchSourceSet)
    runs {
        create("clientBench") {
            client()
            name("Minecraft Client (benchmark)")
            source(benchSourceSet)
            // sc.current.version, not minecraftVersion: inside loom { } that name is Loom's own setting.
            runDirectory = rootProject.file("run-bench/${sc.current.version}")
            programArgs("--width", "1920", "--height", "1080")
            vmArgs("-Xmx4G", "-Xms4G")
        }
    }
}

tasks.matching { it.name == "runClientBench" }.configureEach {
    val exec = this as JavaExec
    exec.systemProperty("snowball.bench", project.findProperty("bench")?.toString() ?: "default")
    exec.systemProperty("snowball.bench.out", rootProject.file("../docs/perf/raw/$minecraftVersion").absolutePath)
    project.findProperty("benchSetup")?.let { exec.systemProperty("snowball.bench.setup", it.toString()) }
    project.findProperty("benchWarmup")?.let { exec.systemProperty("snowball.bench.warmup", it.toString()) }
    project.findProperty("benchCapture")?.let { exec.systemProperty("snowball.bench.capture", it.toString()) }
    // The recorded numbers are on OpenGL, so new ones stay comparable.
    if (sc.current.parsed >= "26.2") exec.args("--graphicsBackend", "opengl")
}

// The scene benchmark (docs/overhaul/01-benchmark.md): another development-only mod in its own source
// set. Built to its own jar, so tools/perf/scene_bench.py can start the real release jar with it, the
// way the launcher does.
//   ./gradlew :26.2:sceneBenchJar
val sceneBenchSourceSet: SourceSet = sourceSets.create("scenebench") {
    compileClasspath += sourceSets["main"].compileClasspath + sourceSets["main"].output
}
tasks.named<ProcessResources>(sceneBenchSourceSet.processResourcesTaskName) {
    val props = mapOf("minecraft" to minecraftVersion, "java" to requiredJava.majorVersion)
    inputs.properties(props)
    filesMatching("*.json") { expand(props) }
}
fun AbstractArchiveTask.sceneBench(name: String) {
    group = "verification"
    description = "Builds the development-only scene benchmark into build/scenebench/"
    archiveBaseName = name
}
if (sc.current.parsed >= "26.1") {
    tasks.register<Jar>("sceneBenchJar") {
        sceneBench("snowball-scenebench")
        from(sceneBenchSourceSet.output)
        destinationDirectory = rootProject.layout.buildDirectory.dir("scenebench")
    }
} else {
    // A real 1.21.x game has no Mojang names, so the jar is remapped the way the mod's own is.
    val named = tasks.register<Jar>("sceneBenchNamedJar") {
        sceneBench("snowball-scenebench-named")
        from(sceneBenchSourceSet.output)
        destinationDirectory = layout.buildDirectory.dir("scenebench")
    }
    tasks.register<net.fabricmc.loom.task.RemapJarTask>("sceneBenchJar") {
        sceneBench("snowball-scenebench")
        inputFile = named.flatMap { it.archiveFile }
        classpath.from(sceneBenchSourceSet.compileClasspath)
        destinationDirectory = rootProject.layout.buildDirectory.dir("scenebench")
    }
}
