plugins {
    id("dframework.java-conventions")
    id("dframework.deck-help")
    `java-library`
    `java-test-fixtures`   // answers in place of a person, for the tests of every version
}

description = "Office's engine. For now it's DVerba's: one model of a document, its undo, find and replace, reading and writing " +
    "plain and rich text, and saving as PDF. It has no Swing, JavaFX or browser code, so all three versions can share it."

dependencies {
    api(project(":dframework-core"))
    implementation(libs.pdfbox)   // PDFs with their fonts inside. Its Bouncy Castle is only for encrypted ones, and is left out
}

deckHelp {
    chapter = "Office"
}

tasks.test {
    // The file for trying in Microsoft Word, which a test compares with what DVerba writes now.
    inputs.file(rootProject.file("docs/office/dverba-sample.rtf"))
}
