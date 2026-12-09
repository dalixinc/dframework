plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Git Browser for Swing: a DFramework plugin for exploring git repositories read-only, showing every command it runs"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-git-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.git.swing")
    }
}
