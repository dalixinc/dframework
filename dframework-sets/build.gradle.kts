plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Sets and Numbers for Swing: the first mathematics lesson, under Learning System on the Outlook bar"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-sets-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.sets.swing")
    }
}
