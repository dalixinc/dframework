/**
 * DVisualiser's engine, with no user interface toolkit: reading equations, their values, the points to plot, the ranges
 * and the graph, which the Swing and JavaFX Cartridges draw, and a web version can later.
 */
module com.dframework.dvisualiser {
    requires transitive com.dframework.core;
    requires transitive com.dframework.kb;   // reads the help

    exports com.dframework.dvisualiser;

    // The logo is read as a resource by the Swing and JavaFX applications.
    opens com.dframework.dvisualiser;
}
