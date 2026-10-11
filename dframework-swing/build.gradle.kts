plugins {
    id("dframework.java-conventions")
    `java-library`
    `maven-publish`
}

description = "DFramework for Swing: batteries-included extensions of the standard Swing components"

dependencies {
    api(project(":dframework-core"))
    implementation(libs.flatlaf)
}

val libraryVersion = project.version.toString()
tasks.jar {
    manifest {
        attributes(
            "Automatic-Module-Name" to "com.dframework.swing",
            "Implementation-Title" to "DFramework for Swing",
            "Implementation-Version" to libraryVersion,
        )
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "dframework-swing"
            from(components["java"])
        }
    }
}
