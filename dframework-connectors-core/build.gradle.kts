plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Connectors Demo's engine: SQL queries through JDBC (SQLite, PostgreSQL, MySQL), a read-only guard, a sample bookshop database, a sample REST API and a REST client, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
    // The three JDBC drivers. They're used only through java.sql's DriverManager, which finds them by their
    // META-INF/services entries; the module-info requires them so that they're on the module path and in exports.
    implementation(libs.sqlite.jdbc)
    implementation(libs.postgresql)
    implementation(libs.mysql.connector.j)
}

// The PostgreSQL and MySQL drivers are automatic modules.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic")
}

// The sample API on its own: ./gradlew :dframework-connectors-core:runSampleApi (Ctrl+C stops it).
tasks.register<JavaExec>("runSampleApi") {
    group = "application"
    description = "Runs Connectors Demo's sample bookshop API on http://127.0.0.1:8765/api/ until stopped."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.dframework.connectors.SampleApi")
    standardInput = System.`in`
}
