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
    implementation("org.bstats:bstats-bukkit:3.2.1")
    implementation("org.popcraft:chunky-nbt:1.3.127")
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
