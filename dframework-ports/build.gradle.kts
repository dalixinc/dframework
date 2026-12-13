plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Port Watch for Swing: a DFramework plugin showing who is listening on which port and who they're talking to"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-ports-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.ports.swing")
    }
}
