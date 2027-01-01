plugins {
    id("dframework.java-conventions")
    application
    id("dframework.app-decks")
}

description = "Showcase application for DFramework"

dependencies {
    implementation(project(":dframework-swing"))
    // The D Server's engine, which serves DFramework Web for the Web group.
    implementation(project(":dframework-serve-core"))
    // DFramework Web's local API, so its DNS Dig can use this computer's dig (Local dig).
    implementation(project(":dframework-web-api"))
    // Kunststoff (2004) is not published to Maven Central, so it is vendored in libs/.
    runtimeOnly(files("$rootDir/libs/kunststoff.jar"))
    // Plugins are found at runtime through ServiceLoader; the demo's code never refers to them.
    runtimeOnly(project(":dframework-dig"))
    runtimeOnly(project(":dframework-git"))
    runtimeOnly(project(":dframework-time"))
    runtimeOnly(project(":dframework-apps"))
    runtimeOnly(project(":dframework-serve"))
    runtimeOnly(project(":dframework-ports"))
    runtimeOnly(project(":dframework-certs"))
    runtimeOnly(project(":dframework-os"))
    runtimeOnly(project(":dframework-sig"))
    runtimeOnly(project(":dframework-connectors"))
    runtimeOnly(project(":dframework-substack"))
    runtimeOnly(project(":dframework-kb"))
    runtimeOnly(project(":dframework-relativity"))
    runtimeOnly(project(":dframework-escape"))
    runtimeOnly(project(":dframework-spring"))
    runtimeOnly(project(":dframework-orbits"))
    runtimeOnly(project(":dframework-gravity"))
    runtimeOnly(project(":dframework-processor"))
    runtimeOnly(project(":dframework-sets"))
    runtimeOnly(project(":dframework-towers"))
    runtimeOnly(project(":dframework-builder"))
    // The Claude-backed AI assistant, also found at runtime (needs ANTHROPIC_API_KEY to answer).
    runtimeOnly(project(":dframework-ai"))
    // Only so the User Guide's JavaFX examples can be compiled by the test.
    testImplementation(project(":dframework-fx"))
    // And the D Server chapter's engine example.
    // And Port Watch's.
    testImplementation(project(":dframework-ports-core"))
    testImplementation(project(":dframework-certs-core"))
    testImplementation(project(":dframework-os-core"))
    testImplementation(project(":dframework-sig-core"))
    testImplementation(project(":dframework-connectors-core"))
    testImplementation(project(":dframework-substack-core"))
    testImplementation(project(":dframework-kb-core"))
    testImplementation(project(":dframework-relativity-core"))
    testImplementation(project(":dframework-escape-core"))
    testImplementation(project(":dframework-spring-core"))
    testImplementation(project(":dframework-orbits-core"))
    testImplementation(project(":dframework-gravity-core"))
    testImplementation(project(":dframework-processor-core"))
    testImplementation(project(":dframework-sets-core"))
    testImplementation(project(":dframework-towers-core"))
    testImplementation(project(":dframework-builder-core"))
    testImplementation(project(":dframework-tracker-core"))
}

// The User Guide's examples are compiled by a test, so it must re-run when the guide changes.
tasks.test {
    inputs.file(rootProject.file("docs/USER_GUIDE.md"))
}

// The applets both demos can run, such as Disk Doctor: --args="--applet disk-doctor"
tasks.processResources {
    from(rootProject.file("applets")) { into("applets") }
}

application {
    mainClass = "com.dframework.demo.DemoApp"
}

dependencies {
    // Runs the copies that the App Decks' Export… button makes.
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })
}
