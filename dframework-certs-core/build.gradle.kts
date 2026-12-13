plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "The Certificate Inspector's engine: a server's TLS certificate chain, who signed what and when each expires, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
