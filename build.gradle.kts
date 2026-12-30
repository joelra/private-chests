import net.fabricmc.loom.api.LoomGradleExtensionAPI

plugins {
	java
	`maven-publish`
	// fabric-loom handles the unobfuscated 26.x versions; fabric-loom-remap is
	// its variant for obfuscated/intermediary versions up to 1.21.11. Their
	// version is set in settings.gradle.kts.
	id("net.fabricmc.fabric-loom") apply false
	id("net.fabricmc.fabric-loom-remap") apply false
}

// Each Stonecutter node builds this script with its own versions/*/gradle.properties
fun prop(name: String) = property(name).toString()

val legacyMinecraft = prop("minecraft_version").startsWith("1.")
apply(plugin = if (legacyMinecraft) "net.fabricmc.fabric-loom-remap" else "net.fabricmc.fabric-loom")
val loom = the<LoomGradleExtensionAPI>()

version = "${prop("mod_version")}+${stonecutter.current.version}"
group = prop("maven_group")

val javaVersion = prop("java_version").toInt()

base {
	archivesName = prop("archives_base_name")
}

// Mods that show what a player is looking at. Support for one is built only if its
// version is set in versions/*/gradle.properties, so a Minecraft version it has not
// been released for yet can go without. The value is what its class names start with.
val overlayMods = mapOf("jade" to "Jade", "wthit" to "Wthit", "theoneprobe" to "TheOneProbe")
val supportedOverlays = overlayMods.keys.filter { hasProperty("${it}_version") }
val testedOverlays = supportedOverlays.filter { findProperty("${it}_tested") != "false" }

repositories {
	exclusiveContent {
		forRepository {
			maven("https://api.modrinth.com/maven") { name = "Modrinth" }
		}
		filter { includeGroup("maven.modrinth") }
	}
}

// There is no client code; the split only keeps client classes off main's
// classpath, so using one by accident fails to compile.
loom.splitEnvironmentSourceSets()

// In-world tests live in their own source set (and mod) so they stay out of the release jar
val main = sourceSets.main.get()
val gametest = sourceSets.create("gametest") {
	compileClasspath += main.compileClasspath + main.output
	runtimeClasspath += main.runtimeClasspath + main.output
}

// The tests that need the overlay mods are apart from the others: The One Probe adds
// items, so a dev server that has it turns away players who don't
val overlaytest = sourceSets.create("overlaytest") {
	compileClasspath += gametest.compileClasspath + gametest.output
	runtimeClasspath += gametest.runtimeClasspath + gametest.output
}
if (legacyMinecraft) {
	loom.createRemapConfigurations(gametest)
	loom.createRemapConfigurations(overlaytest)
}

fun leaveOutOverlays(sources: SourceSet, included: List<String>) {
	val leftOut = overlayMods.filterKeys { it !in included }.values
	sources.java.exclude(leftOut.map { "**/$it*.java" })
	tasks.named<ProcessResources>(sources.processResourcesTaskName) {
		inputs.property("leftOutOverlays", leftOut.toList())
		// Naming a class that is not there would crash the overlay mod
		filesMatching("fabric.mod.json") {
			filter { line -> line.takeUnless { leftOut.any { name -> ".$name" in it } } }
		}
		if ("wthit" !in included) {
			exclude("wthit_plugins.json")
		}
	}
}
leaveOutOverlays(main, supportedOverlays)
leaveOutOverlays(overlaytest, testedOverlays)

loom.mods {
	register("private-chests") {
		sourceSet(main)
	}
	register("private-chests-gametest") {
		sourceSet(gametest)
	}
	register("private-chests-overlaytest") {
		sourceSet(overlaytest)
	}
}

loom.runs {
	named("server") {
		// Makes the tests available in the dev server through /test
		sourceSet = gametest.name
	}
	register("gametest") {
		server()
		sourceSet = overlaytest.name
		displayName = "Game Test"
		jvmArguments.add("-Dfabric-api.gametest")
		jvmArguments.add("-Dfabric-api.gametest.report-file=${layout.buildDirectory.get()}/junit-gametest.xml")
		runDirectory = layout.buildDirectory.dir("gametest")
	}
}

dependencies {
	// To change the versions see the versions/*/gradle.properties files
	"minecraft"("com.mojang:minecraft:${prop("minecraft_version")}")

	if (legacyMinecraft) {
		"mappings"(loom.officialMojangMappings())
	}
	val modApi = if (legacyMinecraft) "modImplementation" else "implementation"
	modApi("net.fabricmc:fabric-loader:${prop("loader_version")}")
	modApi("net.fabricmc.fabric-api:fabric-api:${prop("fabric_version")}")

	fun modrinth(name: String) = "maven.modrinth:$name:"
	val overlayDependencies = mapOf(
		"jade" to listOf(modrinth("jade") + findProperty("jade_version")),
		"wthit" to listOf(modrinth("wthit") + findProperty("wthit_version"), modrinth("badpackets") + findProperty("badpackets_version")),
		"theoneprobe" to listOf(modrinth("the-one-probe") + findProperty("theoneprobe_version"),
			modrinth("forge-config-api-port") + findProperty("forgeconfigapiport_version")),
	)
	for (overlay in supportedOverlays) {
		(if (legacyMinecraft) "modCompileOnly" else "compileOnly")(overlayDependencies.getValue(overlay).first())
	}
	for (dependency in testedOverlays.flatMap(overlayDependencies::getValue)) {
		(if (legacyMinecraft) "modOverlaytestImplementation" else "overlaytestImplementation")(dependency)
	}
	// With -Poverlay=jade, the dev server has that mod, to look at locks with a real client
	findProperty("overlay")?.let { overlay ->
		require(overlay in overlayMods) { "Unknown overlay $overlay, use one of ${overlayMods.keys}" }
		if (overlay in supportedOverlays) {
			for (dependency in overlayDependencies.getValue(overlay.toString())) {
				(if (legacyMinecraft) "modGametestRuntimeOnly" else "gametestRuntimeOnly")(dependency)
			}
		}
	}

	testImplementation("net.fabricmc:fabric-loader-junit:${prop("loader_version")}")
}

java {
	// Loom will automatically attach sourcesJar to a RemapSourcesJar task and to the "build" task
	// if it is present.
	// If you remove this line, sources will not be generated.
	withSourcesJar()
	toolchain {
		languageVersion = JavaLanguageVersion.of(javaVersion)
	}

	sourceCompatibility = JavaVersion.toVersion(javaVersion)
	targetCompatibility = JavaVersion.toVersion(javaVersion)
}

tasks {
	test {
		useJUnitPlatform()
		testLogging {
			events("passed", "failed", "skipped")
		}
	}

	processResources {
		val modProperties = mapOf(
			"version" to version.toString(),
			"minecraft_range" to prop("minecraft_range"),
			"java_version" to prop("java_version"),
		)
		val mixinProperties = mapOf("mixin_java_level" to prop("mixin_java_level"))
		inputs.properties(modProperties + mixinProperties)

		filesMatching("fabric.mod.json") { expand(modProperties) }
		filesMatching("private-chests.mixins.json") { expand(mixinProperties) }
	}

	withType<JavaCompile>().configureEach {
		options.release = javaVersion
	}

	jar {
		val suffix = base.archivesName.get()
		inputs.property("archivesName", suffix)

		from(rootProject.file("LICENSE")) {
			rename { "${it}_$suffix" }
		}
	}
}

publishing {
	publications {
		create<MavenPublication>("mavenJava") {
			artifactId = prop("archives_base_name")
			from(components["java"])
		}
	}
}
