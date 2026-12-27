plugins {
    alias(libs.plugins.hangar.publish)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.io/repository/maven-public/")
}

dependencies {
    compileOnly(libs.paper.api)
    implementation(libs.event.api) {
        exclude(module = "guava")
        exclude(module = "checker-qual")
    }
    implementation(libs.bstats.bukkit)
    implementation(libs.chunky.nbt)
    api(project(":bolt-common"))
    implementation(project(":bolt-folia"))
}

tasks {
    processResources {
        val properties = mapOf(
            "name" to project.property("artifactName")!!,
            "version" to project.version,
            "group" to project.group,
            "description" to project.property("description")!!
        )
        inputs.properties(properties)
        filesMatching("plugin.yml") {
            expand(properties)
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

hangarPublish {
    publications.register("plugin") {
        version.set("${project.version}")
        id.set("${project.property("hangarProjectId")}")
        channel.set("Release")
        apiKey.set(providers.environmentVariable("PUBLISH_TOKEN_HANGAR"))
        platforms {
            paper {
                jar.set(tasks.shadowJar.flatMap { it.archiveFile })
                platformVersions.set("${project.property("releaseMinecraftVersions")}".split(","))
            }
        }
    }
}
