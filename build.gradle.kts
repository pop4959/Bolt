import me.modmuss50.mpp.ReleaseType

plugins {
    id("java-library")
    id("maven-publish")
    alias(libs.plugins.shadow)
    alias(libs.plugins.mod.publish)
}

val buildNumber = commitsSinceLastTag()

subprojects {
    plugins.apply("java-library")
    plugins.apply("maven-publish")
    plugins.apply("com.gradleup.shadow")

    group = "${project.property("group")}"
    version = "${project.property("version")}.$buildNumber"

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }
        withSourcesJar()
    }

    tasks {
        withType<JavaCompile> {
            options.encoding = "UTF-8"
            options.release = 25
            options.compilerArgs.add("-Xlint:deprecation,removal")
        }
        jar {
            archiveClassifier.set("noshade")
        }
        shadowJar {
            archiveClassifier.set("")
            archiveFileName.set("${project.property("artifactName")}-${project.version}.jar")
        }
        build {
            dependsOn(shadowJar)
        }
    }

    publishing {
        repositories {
            if (project.hasProperty("mavenUsername") && project.hasProperty("mavenPassword")) {
                maven {
                    credentials {
                        username = "${project.property("mavenUsername")}"
                        password = "${project.property("mavenPassword")}"
                    }
                    url = uri("https://repo.codemc.io/repository/maven-releases/")
                }
            }
        }
        publications {
            create<MavenPublication>("maven") {
                groupId = "${project.group}"
                artifactId = project.name
                version = "${project.version}"
                from(components["java"])
            }
        }
    }
}

val releaseVersion = "${project.property("version")}.$buildNumber"

publishMods {
    version.set(releaseVersion)
    displayName.set("Bolt $releaseVersion")
    changelog.set("")
    type.set(ReleaseType.STABLE)

    modrinth {
        accessToken.set(providers.environmentVariable("PUBLISH_TOKEN_MODRINTH"))
        projectId.set("${project.property("modrinthProjectId")}")
        file.set(project(":bolt-bukkit").tasks.named<AbstractArchiveTask>("shadowJar").flatMap { it.archiveFile })
        modLoaders.addAll("paper", "folia")
        minecraftVersions.addAll("${project.property("releaseMinecraftVersions")}".split(","))
    }
}

fun commitsSinceLastTag(): String {
    val tagDescription = providers.exec {
        commandLine("git", "describe", "--tags")
        isIgnoreExitValue = true
    }.standardOutput.asText.get()
    return tagDescription.split('-').getOrElse(1) { "0" }
}
