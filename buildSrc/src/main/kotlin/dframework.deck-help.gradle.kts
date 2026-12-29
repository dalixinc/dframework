// An App Deck's online help, for its core module. The help is help.md, beside its Help class. This cuts the App Deck's
// chapter from docs/USER_GUIDE.md into guide.md beside it, so that there's only one to write, and it opens with no
// internet. The module says which chapter: deckHelp { chapter = "DPaint" }.

plugins {
    `java-library`
}

interface DeckHelpExtension {
    /** The chapter's name, without its number, which is the App Deck's name too. */
    val chapter: Property<String>
}

val deckHelp = extensions.create<DeckHelpExtension>("deckHelp")

val helpGuide by tasks.registering {
    description = "Cuts the App Deck's chapter from the User Guide, for its help."
    val guide = rootProject.layout.projectDirectory.file("docs/USER_GUIDE.md").asFile
    val folder = layout.buildDirectory.dir("generated/help")
    val chapter = deckHelp.chapter
    val path = "com/dframework/${project.name.removePrefix("dframework-").removeSuffix("-core")}/guide.md"
    inputs.file(guide).withPathSensitivity(PathSensitivity.NONE)
    inputs.property("chapter", chapter)
    outputs.dir(folder)
    doLast {
        val lines = guide.readLines()
        val start = lines.indexOfFirst { it.matches(Regex("## \\d+\\. " + Regex.escape(chapter.get()))) }
        check(start >= 0) { "docs/USER_GUIDE.md has no chapter called ${chapter.get()}" }
        val rest = lines.drop(start + 1).takeWhile { !it.startsWith("## ") && it != "---" }
        val file = folder.get().file(path).asFile
        file.parentFile.mkdirs()
        file.writeText((listOf(lines[start]) + rest).joinToString("\n", postfix = "\n"))
    }
}

sourceSets.main {
    resources.srcDir(helpGuide)
}

dependencies {
    // Reads the help and the chapter.
    api(project(":dframework-kb-core"))
}
