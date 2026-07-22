plugins {
    id("java")
    id("com.gradleup.shadow") version "8.3.5"
    id("com.modrinth.minotaur") version "2.8.10"
}

group = "cn.whiteg"
version = "1.2.0"
description = "BNes - NES Emulator Minecraft Plugin"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

sourceSets {
    main {
        java {
            setSrcDirs(listOf("src"))
        }
        resources {
            setSrcDirs(listOf("res"))
        }
    }
    test {
        java {
            setSrcDirs(listOf("test"))
        }
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.plasmoverse.com/releases")
    maven("https://repo.codemc.io/repository/maven-releases/")
}

dependencies {
    // Paper API (provides Bukkit/Spigot API + Paper extensions)
    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")

    // Vault API (soft dependency)
    compileOnly("com.github.MilkBowl:VaultAPI:1.7")

    // Optional packet backends. PacketEvents is preferred at runtime, then
    // ProtocolLib, with a native Paper/NMS sender as the final fallback.
    compileOnly("com.github.retrooper:packetevents-spigot:2.13.0")
    compileOnly("net.dmulloy2:ProtocolLib:5.4.0")

    // Official Nestalgia JitPack library coordinate.
    implementation("com.github.tiagohm.nestalgia:core:main-SNAPSHOT")
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.2.0")

    // Plasmo Voice API (soft dependency)
    compileOnly("su.plo.voice.api:server:2.1.13")
    compileOnly("su.plo.voice.api:server-proxy-common:2.1.13")
    compileOnly("su.plo.slib:api-server:1.5.4")

    // Kotlin stdlib (needed by Plasmo Voice @Addon annotation)
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:2.1.0")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
}

tasks {
    compileJava {
        options.encoding = Charsets.UTF_8.name()
        options.release.set(21)
    }

    processResources {
        // Bundle the repository icon so Plasmo Voice can register it as the
        // source-line icon through Plugin#getResource.
        from("icon.png")

        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }

    test {
        useJUnitPlatform()
    }

    shadowJar {
        archiveClassifier.set("")
    }

    build {
        dependsOn(shadowJar)
    }
}

artifacts {
    archives(tasks.shadowJar)
}

modrinth {
    token.set(providers.environmentVariable("MODRINTH_TOKEN"))
    projectId.set(providers.environmentVariable("MODRINTH_PROJECT_ID"))
    versionNumber.set(project.version.toString())
    versionName.set("BNes-Fork ${project.version}")
    versionType.set("release")
    uploadFile.set(tasks.shadowJar)
    // Modrinth's upload API only accepts concrete game-version variants here;
    // the aggregate labels shown by its UI (for example 1.21.x) are not valid.
    gameVersions.addAll(
        "1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5",
        "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11",
        "26.1", "26.1.1", "26.1.2", "26.2"
    )
    loaders.addAll("paper", "spigot", "folia")
    dependencies {
        optional.project("packetevents")
        optional.project("plasmo-voice")
    }
    changelog.set(providers.fileContents(layout.buildDirectory.file("changelog.md")).asText
        .orElse("See the GitHub release for changes in this version."))
    syncBodyFrom.set(rootProject.file("README.md").readText())
}
