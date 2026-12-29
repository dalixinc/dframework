plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "Office for Swing: DVerba, the word processor, in a standalone App Deck"

dependencies {
    implementation(project(":dframework-swing"))
    api(project(":dframework-office-core"))
    testImplementation(testFixtures(project(":dframework-office-core")))   // answers in place of a person
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })   // runs an exported copy
    implementation(project(":dframework-kb"))   // shows the help
    runtimeOnly(project(":dframework-office-web"))   // its server, for Export Office to put in a zip
    // Kunststoff (2004) is not published to Maven Central, so it is vendored in libs/. It joins the Theme menu.
    runtimeOnly(files("$rootDir/libs/kunststoff.jar"))
}

application {
    mainClass = "com.dframework.office.swing.OfficeApp"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.office.swing")
    }
}
