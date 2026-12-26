plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "How a Processor Works for Swing: a visual tutorial under Tutorials on the Outlook bar, stepping a small processor through fetch, decode and execute"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-processor-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.processor.swing")
    }
}
