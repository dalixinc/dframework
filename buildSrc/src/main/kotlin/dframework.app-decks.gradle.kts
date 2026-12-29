// The App Decks that run on their own, on the class path, for a Master Studio to start in their own processes and to
// export. Their jars aren't on Master Studio's own path, so their Cartridges stay off its bar and JasperReports'
// libraries don't meet its modules. The run task names their jars; a download has them in folders beside lib, such as
// tracker-three and tracker-three-web.
//
// They're found by their modules, so nothing here changes for a new one: dframework-x (Swing), dframework-x-fx (JavaFX)
// and dframework-x-web (its server, with its page in web/x). Its id is x, but for Tracker Three's, which came first.
// OwnPrograms, in dframework-core, describes each one, and a test fails if the two don't have the same App Decks.

plugins {
    application
}

val modules: Set<String> = rootProject.childProjects.keys
val desktop = if (project.name.contains("-fx")) "-fx" else ""   // each Master Studio has its own kind
val deckModules = modules.filter { it.endsWith("-web") }.map { it.removeSuffix("-web") }
    .filter { it in modules && "$it-fx" in modules }.sorted()

fun idOf(module: String) = if (module == "dframework-tracker") "tracker-three" else module.removePrefix("dframework-")

fun jarsOf(id: String, module: String): Configuration {
    val jars = configurations.create("deck-$id") {
        isCanBeConsumed = false
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category::class.java, Category.LIBRARY))
            attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements::class.java, LibraryElements.JAR))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling::class.java, Bundling.EXTERNAL))
        }
    }
    dependencies.add(jars.name, dependencies.project(mapOf("path" to ":$module")))
    return jars
}

/** Each folder's name, and its jars: an App Deck's desktop version, and its web version's server. */
val decks: Map<String, FileCollection> = deckModules.flatMap { module ->
    listOf(idOf(module) to files(jarsOf(idOf(module), module + desktop)),
        "${idOf(module)}-web" to files(jarsOf("${idOf(module)}-web", "$module-web")))
}.toMap()

tasks.named<JavaExec>("run") {
    // Local, not read from the script in doFirst: Gradle's configuration cache can't save a script, and fails the run.
    val paths = decks
    inputs.files(paths.values)
    doFirst {
        paths.forEach { (deck, jars) -> systemProperty("dframework.deck.$deck.path", jars.asPath) }
    }
}

distributions.main {
    contents {
        decks.forEach { (deck, jars) -> from(jars) { into(deck) } }
        // The browser version built in web/, if it's built: each server has its own page, and what the pages share.
        deckModules.forEach { module ->
            from(rootProject.layout.projectDirectory.dir("web/dist")) {
                into("${idOf(module)}-web/site")
                exclude("index.html", "applets/**")
                exclude((deckModules - module).map { it.removePrefix("dframework-") + "/**" })
            }
        }
    }
}

// The tests export every App Deck and use the copies, so they need the same jars, and the list of what was found.
tasks.named<Test>("test") {
    val paths = decks
    inputs.files(paths.values)
    systemProperty("test.decks", deckModules.joinToString(",") { idOf(it) })
    doFirst {
        paths.forEach { (deck, jars) -> systemProperty("test.deck.$deck", jars.asPath) }
    }
}
