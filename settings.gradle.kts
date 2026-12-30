pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
    }

    // build.gradle.kts applies one of these per Minecraft version
    val loomVersion = providers.gradleProperty("loom_version").get()
    plugins {
        id("net.fabricmc.fabric-loom") version loomVersion
        id("net.fabricmc.fabric-loom-remap") version loomVersion
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.2"
}

rootProject.name = "private-chests"

stonecutter {
    create(rootProject) {
        versions("1.21.11", "26.1.1", "26.2", "26.3", "26.4.1")
        vcsVersion = "26.4.1"
    }
}
