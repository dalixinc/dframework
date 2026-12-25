plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Cartridge Builder for Swing: drag DFramework's widgets onto a page, wire them to a SQL or REST connector, and try the Cartridge straight away"

dependencies {
    implementation(project(":dframework-swing"))
    api(project(":dframework-builder-core"))
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.builder.swing")
    }
}
