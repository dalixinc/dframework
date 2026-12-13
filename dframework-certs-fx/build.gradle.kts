plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The Certificate Inspector for JavaFX: a DFramework plugin showing a server's TLS certificate chain"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-certs-core"))
}
