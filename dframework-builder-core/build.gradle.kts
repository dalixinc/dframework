plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Cartridge Builder's engine: the design of a built Cartridge (its widgets, connectors and actions), the file it's saved in, the checks on it, and running its connectors, shared by the builder and the Cartridges it builds"

dependencies {
    api(project(":dframework-core"))
    api(project(":dframework-connectors-core"))
}

// The User Guide's example file is read by a test, so it must re-run when the guide changes.
tasks.test {
    inputs.file(rootProject.file("docs/USER_GUIDE.md"))
}
