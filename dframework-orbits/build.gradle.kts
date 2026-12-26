plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Orbits for Swing: a visual tutorial under Tutorials on the Outlook bar, showing that an orbit is falling around a planet"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-orbits-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.orbits.swing")
    }
}
