plugins {
    id("dframework.java-conventions")
    `java-library`
    application
}

description = "Office for JavaFX: DVerba, the word processor, in a standalone App Deck"

dependencies {
    implementation(project(":dframework-fx"))
    api(project(":dframework-office-core"))
    testImplementation(testFixtures(project(":dframework-office-core")))   // answers in place of a person
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })   // runs an exported copy
    implementation(project(":dframework-kb-fx"))   // shows the help
    runtimeOnly(project(":dframework-office-web"))   // its server, for Export Office to put in a zip
}

// Office runs on the class path, as DPaint does. OfficeFx starts JavaFX from there.
application {
    mainClass = "com.dframework.office.fx.OfficeFx"
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.dframework.office.fx")
    }
}
