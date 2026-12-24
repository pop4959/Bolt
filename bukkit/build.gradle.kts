plugins {
    id("com.modrinth.minotaur") version "2.+"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.io/repository/maven-public/")
    maven("https://s01.oss.sonatype.org/content/repositories/snapshots/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.1.build.+")
    implementation("net.kyori:event-api:3.0.0") {
        exclude(module = "guava")
        exclude(module = "checker-qual")
    }
    implementation("org.bstats:bstats-bukkit:3.0.2")
    implementation("org.popcraft:chunky-nbt:1.3.127")
    api(project(":bolt-common"))
    implementation(project(":bolt-folia"))
}

tasks {
    processResources {
        inputs.property("version", project.version)
        val name = project.property("artifactName") as String
        val version = project.version
        val group = project.group
        val description = project.property("description") as String
        filesMatching("plugin.yml") {
            expand(
                "name" to name,
                "version" to version,
                "group" to group,
                "description" to description,
            )
        }
    }
    shadowJar {
        minimize {
            exclude(project(":bolt-common"))
            exclude(project(":bolt-folia"))
        }
        relocate("net.kyori.event", "${project.group}.${rootProject.name}.lib.net.kyori.event")
        relocate("org.bstats", "${project.group}.${rootProject.name}.lib.org.bstats")
        relocate("org.popcraft.chunky.nbt", "${project.group}.${rootProject.name}.lib.org.popcraft.chunky.nbt")
        manifest {
            attributes("paperweight-mappings-namespace" to "mojang")
        }
    }
}

modrinth {
    token.set(System.getenv("MODRINTH_TOKEN"))
    projectId.set("bolt")
    versionName.set("${project.property("artifactName")} ${project.version}")
    versionNumber.set("${project.version}")
    versionType.set("release")
    uploadFile.set(tasks.shadowJar)
    gameVersions.addAll(
        "1.18.2",
        "1.19",
        "1.19.1",
        "1.19.2",
        "1.19.3",
        "1.19.4",
        "1.20",
        "1.20.1",
        "1.20.2",
        "1.20.3",
        "1.20.4",
        "1.20.5",
        "1.20.6",
        "1.21",
        "1.21.1",
        "1.21.2",
        "1.21.3",
        "1.21.4"
    )
    loaders.addAll("bukkit", "spigot", "paper", "folia")
}
