plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Signature Manager for Swing: a DFramework plugin for checking a download's hash or its GPG signature"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-sig-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.sig.swing")
    }
}
