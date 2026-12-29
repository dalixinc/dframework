/**
 * DScribbler's engine, with no user interface: notebooks, sections and pages kept as plain text files with their pictures beside them, searching them,
 * and the desk (what's chosen and what's being typed) that the Swing and JavaFX Cartridges draw.
 */
module com.dframework.dscribbler {
    requires transitive com.dframework.core;
    requires transitive com.dframework.kb;   // reads the help
    requires transitive java.desktop;   // writes a pasted picture as a PNG, and turns photos the right way up

    exports com.dframework.dscribbler;

    // The logo is read as a resource by the Swing and JavaFX applications.
    opens com.dframework.dscribbler;
}
