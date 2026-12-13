plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The Certificate Inspector for Swing: a DFramework plugin showing a server's TLS certificate chain"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-certs-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.certs.swing")
    }
}
