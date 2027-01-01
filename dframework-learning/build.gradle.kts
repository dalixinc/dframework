plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The Image 7 Learning System's screen for Swing: one for every lesson, and the Cartridge that each lesson extends"

dependencies {
    api(project(":dframework-swing"))
    api(project(":dframework-learning-core"))
    // Special Relativity's Swing pieces: the drawing panel, wrapped sentences and the How it works window.
    implementation(project(":dframework-relativity"))
    // The screen is tested with every lesson.
    testImplementation(project(":dframework-sets-core"))
    testImplementation(project(":dframework-towers-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.learning.swing")
    }
}
