plugins {
    id("java")
    id("com.gradleup.shadow") version "8.3.5"
}

group = "cn.whiteg"
version = "1.0.0"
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
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.plasmoverse.com/releases")
}

dependencies {
    // Paper API (provides Bukkit/Spigot API + Paper extensions)
    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")

    // Vault API (soft dependency)
    compileOnly("com.github.MilkBowl:VaultAPI:1.7")

    // halfnes - NES emulator core (JitPack tag: 062)
    implementation("com.github.andrew-hoffman:halfnes:062")

    // Plasmo Voice API (soft dependency)
    compileOnly("su.plo.voice.api:server:2.1.13")
    compileOnly("su.plo.voice.api:server-proxy-common:2.1.13")
    compileOnly("su.plo.slib:api-server:1.5.4")

    // Kotlin stdlib (needed by Plasmo Voice @Addon annotation)
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:2.1.0")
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
