plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Signature Manager's engine: checking a download's hash, reading checksum files, and checking its GPG signature with gpg, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
