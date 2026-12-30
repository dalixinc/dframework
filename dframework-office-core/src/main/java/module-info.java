/**
 * Office's engine, with no user interface. {@code com.dframework.office.verba} is DVerba's, the word processor: a document
 * and everything that can be done to it, and its files.
 */
@SuppressWarnings("requires-automatic")   // PDFBox has only its name in its manifest
module com.dframework.office {
    requires transitive com.dframework.core;
    requires transitive com.dframework.kb;
    requires transitive java.desktop;   // reads a picture's size, and takes one from the clipboard
    requires org.apache.fontbox;
    requires org.apache.pdfbox;
    requires org.apache.pdfbox.io;

    exports com.dframework.office;
    exports com.dframework.office.numeri;
    exports com.dframework.office.recovery;
    exports com.dframework.office.verba;

    // The logo is read as a resource by every version.
    opens com.dframework.office;
}
