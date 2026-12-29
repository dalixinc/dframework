plugins {
    id("dframework.java-conventions")
    application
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
    testImplementation(project(":dframework-builder-core"))
    testImplementation(project(":dframework-tracker-core"))
}

// Tracker Three and Tracker Three for the web, App Decks that run on their own: not on this demo's class path, so
// their Cartridges stay off the demo's bar, but beside it, for the App Decks group to start in their own processes.
// The run task names their jars; a download has them in tracker-three and tracker-three-web folders.
val trackerThree: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
val trackerThreeWeb: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
// DScribbler, another one, in the same way: its jars go in a dscribbler folder.
val dscribbler: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
val dscribblerWeb: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
// DVisualiser, for graphs, in the same way: its jars go in a dvisualiser folder.
val dvisualiser: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
val dvisualiserWeb: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
// DPaint, for pictures, in the same way: its jars go in a dpaint folder.
val dpaint: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
val dpaintWeb: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}
dependencies {
    trackerThree(project(":dframework-tracker"))
    dscribbler(project(":dframework-dscribbler"))
    dvisualiser(project(":dframework-dvisualiser"))
    trackerThreeWeb(project(":dframework-tracker-web"))
    dscribblerWeb(project(":dframework-dscribbler-web"))
    dvisualiserWeb(project(":dframework-dvisualiser-web"))
    dpaint(project(":dframework-dpaint"))
    dpaintWeb(project(":dframework-dpaint-web"))
}
tasks.named<JavaExec>("run") {
    inputs.files(trackerThree, trackerThreeWeb, dscribbler, dscribblerWeb, dvisualiser, dvisualiserWeb, dpaint, dpaintWeb)
    // Local, not read from the script in doFirst: Gradle's configuration cache can't save a script, and fails the run.
    val decks = mapOf<String, FileCollection>(
        "tracker-three" to files(trackerThree),
        "tracker-three-web" to files(trackerThreeWeb),
        "dscribbler" to files(dscribbler),
        "dscribbler-web" to files(dscribblerWeb),
        "dvisualiser" to files(dvisualiser),
        "dvisualiser-web" to files(dvisualiserWeb),
        "dpaint-web" to files(dpaintWeb),
        "dpaint" to files(dpaint),
    )
    doFirst {
        decks.forEach { (deck, jars) -> systemProperty("dframework.deck.$deck.path", jars.asPath) }
    }
}
distributions.main {
    contents {
        from(trackerThree) { into("tracker-three") }
        from(dscribbler) { into("dscribbler") }
        from(dvisualiser) { into("dvisualiser") }
        from(dpaint) { into("dpaint") }
        // Tracker Three for the web: its server, and the browser version built in web/, if it's built.
        from(trackerThreeWeb) { into("tracker-three-web") }
        from(rootProject.layout.projectDirectory.dir("web/dist")) { into("tracker-three-web/site") }
        // DScribbler for the web, in the same way.
        from(dscribblerWeb) { into("dscribbler-web") }
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("dscribbler-web/site")
            exclude("index.html", "tracker/**", "dvisualiser/**", "dpaint/**", "applets/**")
        }
        // And DVisualiser for the web.
        from(dvisualiserWeb) { into("dvisualiser-web") }
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("dvisualiser-web/site")
            exclude("index.html", "tracker/**", "dscribbler/**", "dpaint/**", "applets/**")
        }
        // And DPaint for the web.
        from(dpaintWeb) { into("dpaint-web") }
        from(rootProject.layout.projectDirectory.dir("web/dist")) {
            into("dpaint-web/site")
            exclude("index.html", "tracker/**", "dscribbler/**", "dvisualiser/**", "applets/**")
        }
    }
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

// Its tests export the App Decks and use the copies, so they need the same jars.
dependencies {
    testImplementation((testFixtures(project(":dframework-dpaint-core")) as ModuleDependency).apply { isTransitive = false })
}
tasks.test {
    inputs.files(trackerThree, trackerThreeWeb, dscribbler, dscribblerWeb, dvisualiser, dvisualiserWeb, dpaint, dpaintWeb)
    // Every kind of every App Deck, which takes minutes: -PexportAll. Without it, only Tracker Three gets its own Java.
    systemProperty("test.exportAll", providers.gradleProperty("exportAll").isPresent)
    val decks = mapOf<String, FileCollection>(
        "tracker-three" to files(trackerThree),
        "tracker-three-web" to files(trackerThreeWeb),
        "dscribbler" to files(dscribbler),
        "dscribbler-web" to files(dscribblerWeb),
        "dvisualiser" to files(dvisualiser),
        "dvisualiser-web" to files(dvisualiserWeb),
        "dpaint-web" to files(dpaintWeb),
        "dpaint" to files(dpaint),
    )
    doFirst {
        decks.forEach { (deck, jars) -> systemProperty("test.deck.$deck", jars.asPath) }
    }
}
