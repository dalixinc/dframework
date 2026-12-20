plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "DFramework Web's local API: what the browser version can ask the desktop demos for, starting with DNS Dig's Local dig"

dependencies {
    // DNS Dig's engine: its input rules, options, command, output reader and wording, so nothing is copied.
    api(project(":dframework-dig-core"))
}
