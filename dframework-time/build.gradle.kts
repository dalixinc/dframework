plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Time in Java for Swing: a DFramework plugin that walks through Java's date and time APIs, running every example live"

dependencies {
    implementation(project(":dframework-swing"))
    implementation(project(":dframework-time-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.time.swing")
    }
}
