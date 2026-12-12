plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The D Server for Swing: a DFramework plugin to serve a folder over HTTP and watch the requests"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-serve-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.serve.swing")
    }
}
