plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Escape Velocity for Swing: a visual tutorial under Tutorials on the Outlook bar, showing whether a rocket falls back or keeps going away after its engines stop"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-escape-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.escape.swing")
    }
}
