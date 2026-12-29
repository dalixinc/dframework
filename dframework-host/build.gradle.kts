plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "What every App Deck's web server shares when it runs in hosted mode, on a cloud host: the door in front of it, " +
    "with the web address check, the health check, and the limits on size and memory. The settings are in dframework-core."

dependencies {
    api(project(":dframework-core"))
}
