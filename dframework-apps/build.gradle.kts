plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "App Manager for Swing: a DFramework plugin to see, quit, restart and reset your apps and services"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-apps-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.apps.swing")
    }
}
