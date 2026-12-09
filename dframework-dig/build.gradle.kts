plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DNS Dig for Swing: a DFramework plugin for running and explaining dig lookups"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-dig-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.dig.swing")
    }
}
