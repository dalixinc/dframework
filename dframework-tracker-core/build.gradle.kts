plugins {
    id("dframework.java-conventions")
    id("dframework.deck-help")
    `java-library`
}

description = "Tracker Three's engine: calls, comments, time sheets, customers, contacts and users behind one database " +
    "connector (SQLite for now), access templates, hashed passwords, settings in Java Preferences, and reports made " +
    "with JasperReports. Its Swing and JavaFX Cartridges build on it."

// A small tool, run during the build, that compiles the report designs (.jrxml) into .jasper files. So the
// application never needs a Java compiler to show a report.
val reportCompiler: SourceSet = sourceSets.create("reportCompiler")

dependencies {
    api(project(":dframework-core"))
    api(libs.jasperreports)
    implementation(libs.sqlite.jdbc)
    "reportCompilerImplementation"(libs.jasperreports)
}

deckHelp {
    chapter = "Tracker Three"
}

val compiledReports = layout.buildDirectory.dir("generated/reports")

val compileReports = tasks.register<JavaExec>("compileReports") {
    description = "Compiles Tracker Three's report designs into .jasper files."
    val designs = layout.projectDirectory.dir("src/main/reports")
    inputs.dir(designs)
    outputs.dir(compiledReports)
    classpath = reportCompiler.runtimeClasspath
    mainClass.set("com.dframework.tracker.reportcompiler.CompileReports")
    args(designs.asFile.absolutePath, compiledReports.get().dir("com/dframework/tracker/report").asFile.absolutePath)
}

sourceSets.main {
    resources.srcDir(compiledReports)
}
tasks.processResources {
    dependsOn(compileReports)
}
tasks.named("sourcesJar") {
    dependsOn(compileReports)
}

// JasperReports is an automatic module, and its classes carry Jackson annotations that it needs only when running.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:-requires-automatic", "-Xlint:-requires-transitive-automatic",
        "-Xlint:-classfile"))
}
