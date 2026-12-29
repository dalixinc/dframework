plugins {
    id("dframework.java-conventions")
    `java-library`
    `java-test-fixtures`   // runs an exported copy, for the tests of all three versions
}

description = "DPaint's engine: opens, saves, draws on, fills, crops and scales a picture, with undo and redo. It has no " +
    "Swing or JavaFX, so the Swing, JavaFX and web versions all use it."

dependencies {
    api(project(":dframework-core"))
    // Reads the help and the User Guide's chapter.
    api(project(":dframework-kb-core"))
}

// The User Guide's chapter on DPaint, for its help to open with no internet.
val helpGuide by tasks.registering {
    val guide = rootProject.layout.projectDirectory.file("docs/USER_GUIDE.md").asFile
    val folder = layout.buildDirectory.dir("generated/help")
    inputs.file(guide).withPathSensitivity(PathSensitivity.NONE)
    outputs.dir(folder)
    doLast {
        val lines = guide.readLines()
        val start = lines.indexOfFirst { it.matches(Regex("## \\d+\\. DPaint")) }
        check(start >= 0) { "docs/USER_GUIDE.md has no chapter called DPaint" }
        val rest = lines.drop(start + 1).takeWhile { !it.startsWith("## ") && it != "---" }
        val file = folder.get().file("com/dframework/dpaint/guide.md").asFile
        file.parentFile.mkdirs()
        file.writeText((listOf(lines[start]) + rest).joinToString("\n", postfix = "\n"))
    }
}

sourceSets.main {
    resources.srcDir(helpGuide)
}
