plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "OS Commander for Swing: a DFramework plugin showing what is in this computer and its operating system"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-os-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.os.swing")
    }
}
