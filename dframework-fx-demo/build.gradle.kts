plugins {
    id("dframework.java-conventions")
    application
}

description = "JavaFX showcase for DFramework, hosting its JavaFX plugins"

dependencies {
    implementation(project(":dframework-fx"))
    implementation(libs.atlantafx)
    // Found at run time through ServiceLoader, like the Swing demo's plugins.
    runtimeOnly(project(":dframework-dig-fx"))
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Xlint:-requires-automatic,-requires-transitive-automatic")
}

application {
    mainModule = "com.dframework.fxdemo"
    mainClass = "com.dframework.fxdemo.FxDemoApp"
}
