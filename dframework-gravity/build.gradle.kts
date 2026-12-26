plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "General Relativity for Swing: a visual tutorial under Tutorials on the Outlook bar, showing gravity as curved spacetime"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-gravity-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.gravity.swing")
    }
}
