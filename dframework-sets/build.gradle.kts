plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Sets and Numbers for Swing: mathematics, lesson 1, under Learning System on the Outlook bar"

dependencies {
    implementation(project(":dframework-learning"))
    implementation(project(":dframework-sets-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.sets.swing")
    }
}
