plugins {
    id("dframework.java-conventions")
    id("dframework.deck-help")
    `java-library`
    `java-test-fixtures`   // answers in place of a person, for the tests of every version
}

description = "Office's engine. DVerba's is one model of a document, its undo, find and replace, reading and writing plain and " +
    "rich text, and saving as PDF. DNumeri's is a workbook, its formulas, undo, and OpenDocument and CSV files. It has no Swing, JavaFX or browser code, so all three versions can share it."

dependencies {
    api(project(":dframework-core"))
    implementation(libs.pdfbox)   // PDFs with their fonts inside. Its Bouncy Castle is only for encrypted ones, and is left out
}

deckHelp {
    chapter = "Office"
}

tasks.test {
    // The files for trying in Microsoft Word and Excel, which tests compare with what DVerba and DNumeri write now.
    inputs.files(rootProject.file("docs/office/dverba-sample.rtf"), rootProject.file("docs/office/dnumeri-sample.ods"))
}
