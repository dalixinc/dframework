plugins {
    id("dframework.java-conventions")
    `java-library`
}

description = "Knowledge Base's engine: the articles copied from the Image 7 knowledge base, and the Markdown they're written in read into headings, paragraphs, lists, tables and code, shared by its Swing and JavaFX plugins"

dependencies {
    api(project(":dframework-core"))
}
