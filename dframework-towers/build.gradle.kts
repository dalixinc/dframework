plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Adding to Towers for Swing: mathematics, lesson 2, under Learning System on the Outlook bar"

dependencies {
    implementation(project(":dframework-learning"))
    implementation(project(":dframework-towers-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.towers.swing")
    }
}
