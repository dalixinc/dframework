plugins {
    id("dframework.java-conventions")
    `java-library`
    `maven-publish`
}

description = "DFramework core: the toolkit-neutral logic shared by the Swing and JavaFX libraries"

// Stamp the project version into the library, for DFramework.version().
val libraryVersion = project.version.toString()
tasks.processResources {
    val stamp = mapOf("version" to libraryVersion)   // a local, so the configuration cache can store it
    inputs.properties(stamp)
    filesMatching("com/dframework/core/version.properties") {
        expand(stamp)
    }
}

tasks.jar {
    manifest {
        attributes(
            "Implementation-Title" to "DFramework core",
            "Implementation-Version" to libraryVersion,
        )
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "dframework-core"
            from(components["java"])
        }
    }
}

tasks.test {
    systemProperty("dframework.expectedVersion", libraryVersion)
}
