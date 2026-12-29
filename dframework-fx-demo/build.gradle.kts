plugins {
    id("dframework.java-conventions")
    application
}

description = "JavaFX showcase for DFramework, hosting its JavaFX plugins"

dependencies {
    implementation(project(":dframework-fx"))
    // The D Server's engine, which serves DFramework Web for the Web group.
    implementation(project(":dframework-serve-core"))
    // DFramework Web's local API, so its DNS Dig can use this computer's dig (Local dig).
    implementation(project(":dframework-web-api"))
    // Found at run time through ServiceLoader, like the Swing demo's plugins.
    runtimeOnly(project(":dframework-dig-fx"))
    runtimeOnly(project(":dframework-git-fx"))
    runtimeOnly(project(":dframework-time-fx"))
    runtimeOnly(project(":dframework-apps-fx"))
    runtimeOnly(project(":dframework-serve-fx"))
    runtimeOnly(project(":dframework-ports-fx"))
    runtimeOnly(project(":dframework-certs-fx"))
    runtimeOnly(project(":dframework-os-fx"))
    runtimeOnly(project(":dframework-sig-fx"))
    runtimeOnly(project(":dframework-connectors-fx"))
    runtimeOnly(project(":dframework-substack-fx"))
    runtimeOnly(project(":dframework-kb-fx"))
    runtimeOnly(project(":dframework-relativity-fx"))
    runtimeOnly(project(":dframework-builder-fx"))
    runtimeOnly(project(":dframework-escape-fx"))
    runtimeOnly(project(":dframework-spring-fx"))
    runtimeOnly(project(":dframework-orbits-fx"))
    runtimeOnly(project(":dframework-gravity-fx"))
    runtimeOnly(project(":dframework-processor-fx"))
    // The Claude-backed AI assistant, also found at run time (needs ANTHROPIC_API_KEY to answer).
    runtimeOnly(project(":dframework-ai"))
    // The Swing Cartridges, so the Meta Creator's Export App Deck can make a Swing export here too
    // (Swing is its usual choice). This demo never shows them; they're only copied into exports.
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
    runtimeOnly(project(":dframework-builder"))
    runtimeOnly(project(":dframework-escape"))
    runtimeOnly(project(":dframework-spring"))
    runtimeOnly(project(":dframework-orbits"))
    runtimeOnly(project(":dframework-gravity"))
    runtimeOnly(project(":dframework-processor"))
}

dependencies {
    // The JavaFX export test saves a built Cartridge, as Cartridge Builder does.
    testImplementation(project(":dframework-builder-core"))
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic,-requires-transitive-automatic")
}

// Tracker Three and Tracker Three for the web, App Decks that run on their own, on the class path: not on this demo's
// module path, so their Cartridges stay off the demo's bar and JasperReports' libraries don't meet the demo's
// modules, but beside it, for the App Decks group to start in their own processes. The run task names their jars; a
// download has them in tracker-three and tracker-three-web folders.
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
    trackerThree(project(":dframework-tracker-fx"))
    dscribbler(project(":dframework-dscribbler-fx"))
    dvisualiser(project(":dframework-dvisualiser-fx"))
    trackerThreeWeb(project(":dframework-tracker-web"))
    dscribblerWeb(project(":dframework-dscribbler-web"))
    dvisualiserWeb(project(":dframework-dvisualiser-web"))
    dpaint(project(":dframework-dpaint-fx"))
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

// The applets both demos can run, such as Disk Doctor: --args="--applet disk-doctor"
tasks.processResources {
    from(rootProject.file("applets")) { into("applets") }
}

// A download for another system (-PjavafxPlatform=win, see dframework-fx) is named for it,
// such as dframework-fx-demo-4.3.0-win.zip, and unzips into a folder of the same name.
providers.gradleProperty("javafxPlatform").orNull?.let { platform ->
    distributions.main { distributionClassifier = platform }
}

application {
    mainModule = "com.dframework.fxdemo"
    mainClass = "com.dframework.fxdemo.FxDemoApp"
    // Plugins and the AI assistant are found through ServiceLoader, so no module requires them,
    // and nothing requires the Anthropic SDK's (automatic) modules either. Resolve them all.
    applicationDefaultJvmArgs = listOf("--add-modules=ALL-MODULE-PATH")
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
