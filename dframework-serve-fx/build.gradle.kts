plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The D Server for JavaFX: a DFramework plugin to serve a folder over HTTP and watch the requests"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(project(":dframework-serve-core"))
}
